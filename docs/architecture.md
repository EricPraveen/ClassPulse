# Architecture – ClassPulse

ClassPulse is an assignment-scale real-time classroom polling system implementing six core networking concepts: Java NIO, TCP client-server transport, UDP heartbeats, UDP multicast announcements, multithreaded worker execution with thread-safe shared state, and JSSE/TLS encryption.

---

## 1. High-Level Component Topology

```text
               +-----------------------------+
               |     Lecturer Client(s)      |
               |  (LecturerConsoleApp / CLI) |
               +--------------+--------------+
                              |
                     TCP / TLS (5000 / 5443)
                              |
               +--------------v--------------+       UDP Heartbeat (5001)
               |  Central ClassPulse Server  |<--------------------------+
               |   - Java NIO Event Loop     |                           |
               |   - Bounded WorkerPool      |             +-------------+-------------+
               |   - Classroom & Poll State  |             |     Student Client(s)     |
               +--------------+--------------+             |   (StudentConsoleApp /    |
                              |                            |    UdpHeartbeatClient)    |
                              | Multicast Announcements    +-------------+-------------+
                              | (239.255.42.99:5002)                     |
                              +------------------------------------------+
```

---

## 2. Integrated Request-Response Lifecycle

The interaction across all six networking concepts operates as follows:

```mermaid
sequenceDiagram
    autonumber
    actor Lecturer as Lecturer Console
    actor Student1 as Student 1 (Alice)
    actor Student2 as Student 2 (Bob)
    participant Server as NIO Server (Port 5000)
    participant Worker as WorkerPool (Threads)
    participant State as PollResponseState
    participant UDP as UDP Heartbeat Server (5001)
    participant Multicast as Multicast Group (5002)

    Note over Server: NIO Selector loop running (OP_ACCEPT, OP_READ)
    Lecturer->>Server: Connect TCP (SocketChannel)
    Server->>Lecturer: OP_ACCEPT -> Connection Established

    Lecturer->>Server: CREATE_CLASSROOM ("Prof. Tanenbaum")
    Server->>Worker: Dispatch frame to WorkerPool
    Worker-->>Lecturer: CLASSROOM_CREATED (code="ABC123", lecturerId)

    Lecturer->>Server: CREATE_POLL (code="ABC123", question, options)
    Worker-->>Lecturer: POLL_CREATED (pollId="poll-1", options)

    Note over Server,Multicast: Optional Multicast Announcement
    Server->>Multicast: Publish Announcement ("Poll #1 is open!")
    Multicast-->>Student1: Datagram received
    Multicast-->>Student2: Datagram received

    Student1->>Server: Connect TCP & JOIN_CLASSROOM ("ABC123", "Alice")
    Student2->>Server: Connect TCP & JOIN_CLASSROOM ("ABC123", "Bob")
    Worker-->>Student1: CLASSROOM_JOINED (studentId="stu-1")
    Worker-->>Student2: CLASSROOM_JOINED (studentId="stu-2")

    par Heartbeat Datagrams
        Student1->>UDP: HEARTBEAT (clientId="stu-1")
        Student2->>UDP: HEARTBEAT (clientId="stu-2")
        UDP-->>UDP: StatusTracker marks clients ONLINE
    end

    Student1->>Server: GET_POLL ("ABC123")
    Student2->>Server: GET_POLL ("ABC123")
    Worker-->>Student1: POLL_DETAILS (question, 4 options)
    Worker-->>Student2: POLL_DETAILS (question, 4 options)

    par Concurrent Voting
        Student1->>Server: SUBMIT_ANSWER (pollId, stu-1, option=1)
        Student2->>Server: SUBMIT_ANSWER (pollId, stu-2, option=1)
        Worker->>State: Atomic compare & thread-safe record
    end
    State-->>Worker: Recorded
    Worker-->>Student1: ANSWER_SUBMITTED (status="ACCEPTED")
    Worker-->>Student2: ANSWER_SUBMITTED (status="ACCEPTED")

    Note over Student1: Student 1 attempts double voting
    Student1->>Server: SUBMIT_ANSWER (pollId, stu-1, option=2)
    Worker->>State: Check student submission history
    State-->>Worker: Duplicate rejected
    Worker-->>Student1: ERROR ("DUPLICATE_ANSWER")

    Lecturer->>Server: POLL_RESULTS (pollId="poll-1")
    Worker->>State: Read consistent snapshot
    State-->>Worker: Option 1: 2 votes (100.0%)
    Worker-->>Lecturer: POLL_RESULTS (totalResponses=2, optionResults, percentages)
```

---

## 3. Detailed Architecture by Networking Concept

### A. Java NIO Architecture (`server/nio`)
- **Single-Threaded Selector Loop:** The `NioServer` uses one event thread running `selector.select()` to monitor all client connections for `OP_ACCEPT`, `OP_READ`, and `OP_WRITE`.
- **Non-Blocking Channels:** Server channel (`ServerSocketChannel`) and client channels (`SocketChannel`) operate with `configureBlocking(false)`.
- **Zero-Block Isolation:** I/O threads never execute application business logic or database/blocking calls. Read buffers are accumulated via `ByteBuffer` and decoded by `FrameDecoder`.
- **Clean Disconnects:** Any `EOF` (`bytesRead == -1`) or `IOException` safely cancels the key, closes the channel, and removes the client without crashing the server.

### B. TCP Client Transport & Framing (`client/network`, `common/protocol`)
- **Length-Prefixed Framing:** Solves TCP stream concatenation and fragmentation using a 4-byte big-endian length prefix followed by UTF-8 encoded JSON.
- **`TcpClient`:** Reusable, connection-managed client transport with structured `sendRequest(...)`, timeouts, and auto-reconnect capability.
- **Layered Services:** `LecturerClient` and `StudentClient` encapsulate the raw transport, providing typed APIs (`createClassroom`, `joinClassroom`, `createPoll`, `submitAnswer`, `getPollResults`).

### C. UDP Heartbeat & Client Liveness Monitoring (`server/udp`, `client/network`)
- **Connectionless Monitoring:** Tracks client health independently of the TCP connection using UDP datagrams.
- **Heartbeat Protocol:** Clients periodically send `MessageType.HEARTBEAT` JSON datagrams to port `5001`.
- **`ClientStatusTracker`:** Maintains a thread-safe registry of client statuses. A background daemon cleans up stale records; clients failing to report within the timeout window (default 15s) transition from `ONLINE` to `OFFLINE`.

### D. Multicast Announcements (`server/multicast`, `client/network`)
- **One-to-Many Distribution:** Publishes classroom notices and poll open/close events to group `239.255.42.99:5002` with TTL `1`.
- **`MulticastAnnouncementSender` & `MulticastAnnouncementReceiver`:** Reusable components handling socket option configuration (`IP_MULTICAST_IF`, `IP_MULTICAST_LOOP`, `SO_REUSEADDR`), group membership (`joinGroup`), and asynchronous delivery to listeners.
- **Routable Interface Probing:** Pre-flight checks select interfaces that route multicast, gracefully handling OS-specific reject routes on macOS or restricted networks.

### E. Multithreading & Safe Shared State (`server/concurrency`, `server/poll`)
- **`WorkerPool`:** Bounded thread pool (`classpulse-worker-*`) decoupling the NIO selector loop from application request handling.
- **Thread-Safe Poll State (`PollResponseState`):** Uses `ConcurrentHashMap` for student submission tracking (guaranteeing one vote per student per poll), `AtomicInteger` arrays for vote counts, and per-poll `ReentrantReadWriteLock` to ensure consistent result snapshots during concurrent voting.

### F. Security via JSSE / TLS (`server/security`, `client/network`)
- **TLSv1.3 & TLSv1.2 Support:** Provides authenticated and encrypted communication using standard Java Secure Socket Extension (JSSE).
- **`TlsServer` & `TlsClient`:** Secure channel implementation using `SSLServerSocket` and `SSLSocket` backed by PKCS12 keystores and truststores. Plaintext and unauthorized connections are rejected during the SSL handshake.
