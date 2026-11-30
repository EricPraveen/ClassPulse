# Assignment Report Evidence – ClassPulse

**Course:** IN3111 – Network Programming  
**Project:** ClassPulse Real-Time Classroom Polling System  
**Repository:** https://github.com/EricPraveen/ClassPulse  
**Target Submission Platform:** Java 21 / Apache Maven Multi-Module  

---

## A. Project Overview

### 1. Problem Statement
In university lectures and seminar sessions, gathering feedback or testing student comprehension through verbal queries or shows of hands is slow, prone to peer-pressure bias, and difficult to quantify in real time. Proprietary commercial audience-response systems often require cloud subscriptions, user tracking, or heavy client software.

### 2. Purpose of ClassPulse
ClassPulse is a lightweight, self-hosted Java client–server networking system designed for active learning environments. It allows a lecturer to initialize an in-memory virtual classroom session, broadcast questions, and collect student responses concurrently with zero lost votes. It serves as a comprehensive academic demonstration of fundamental network programming abstractions: asynchronous I/O multiplexing, connection-oriented and connectionless transport protocols, datagram multicasting, multi-threaded state synchronization, and transport layer security.

### 3. Main System Features
- **Centralized Session Coordination:** A single Java NIO server manages active classrooms, poll lifecycles, and client connections.
- **Dynamic Room Codes:** 6-character uppercase codes isolate classroom spaces without requiring external database dependencies.
- **Multiple-Choice Polling:** Lecturers author polls with arbitrary answer choices; students retrieve active questions and submit choices via console interfaces.
- **Integrity Enforcement:** One-vote-per-student locking prevents duplicate submissions per poll.
- **Live Result Aggregation:** Computes instant total vote counts, per-option distributions, and percentages.
- **Presence & Announcement Sidecars:** UDP heartbeat monitoring detects client connectivity lapses; UDP multicast provides broadcast notifications.
- **Encrypted Communication:** Dedicated TLS endpoint provides cryptographic confidentiality and mutual authentication.

---

## B. System Architecture

### 1. Client-Server Architecture
ClassPulse follows a centralized client-server topology where the central server acts as the authoritative coordinator for all classroom and poll state. Clients never communicate peer-to-peer; all interactions pass through the central server.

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

### 2. Module Responsibilities

#### `common` Module (`com.classpulse.common`)
Contains shared data models and protocol framing logic with zero external runtime dependencies other than Gson:
- **`model`:** Immutable domain records including `Classroom`, `Poll`, `Answer`, and `User`.
- **`protocol`:** Standardized message envelopes (`Message`, `MessageType`), JSON serialization helpers (`MessageEncoder`, `MessageDecoder`), and streaming length-prefixed codecs (`FrameCodec`, `ProtocolFramer`).

#### `server` Module (`com.classpulse.server`)
Implements the central backend services and networking listeners:
- **`nio`:** Non-blocking `NioServer` running a single-threaded selector loop over `ServerSocketChannel` and `SocketChannel`.
- **`concurrency`:** `WorkerPool` managing worker threads (`classpulse-worker-*`) to offload request decoding and business logic from the selector thread.
- **`classroom` & `poll`:** In-memory managers (`ClassroomManager`, `PollService`, `AnswerService`) and thread-safe poll state (`PollResponseState`).
- **`udp` & `multicast`:** Standalone datagram services (`UdpHeartbeatServer`, `MulticastAnnouncementSender`).
- **`security`:** Secure socket server (`TlsServer`, `TlsConfig`) backed by JSSE.

#### `client` Module (`com.classpulse.client`)
Encapsulates transport networking and interactive command-line user interfaces:
- **`network`:** Reusable networking components (`TcpClient`, `UdpHeartbeatClient`, `MulticastAnnouncementReceiver`, `TlsClient`).
- **`lecturer`:** `LecturerClient` protocol client and `LecturerConsoleApp` interactive menu loop.
- **`student`:** `StudentClient` protocol client and `StudentConsoleApp` interactive menu loop.

### 3. Client-Server Communication Flow
All TCP traffic uses a uniform framing standard: a 4-byte big-endian integer length prefix followed by UTF-8 encoded JSON payload matching the `Message` envelope schema (`type`, `requestId`, `payload`). When a message arrives at the server:
1. `NioServer` reads bytes from `SocketChannel` into a client `ByteBuffer`.
2. `FrameDecoder` decodes complete frames and passes the `Message` to `WorkerPool`.
3. A worker thread executes the matching message handler (`ClassroomMessageHandler` or `PollMessageHandler`).
4. The worker thread constructs a response `Message`, encodes it, and queues it on the client's output queue.
5. The NIO selector flushes the response frame back to the client socket.

---

## C. Networking Concepts Demonstrated

All six required networking concepts have been implemented, integrated, and verified:

### 1. Java NIO and Non-Blocking I/O
- **Implementation:** `com.classpulse.server.nio` (`NioServer`, `ClientConnection`, `FrameDecoder`).
- **How It Works:** A single selector thread monitors non-blocking `ServerSocketChannel` and client `SocketChannel` instances for `OP_ACCEPT` and `OP_READ`. Instead of allocating one operating system thread per connected client, the selector multiplexes hundreds of concurrent channels efficiently. Channels are set to `configureBlocking(false)`.
- **How It Was Tested:** Unit tests in `NioServerTest` verify channel acceptance, partial frame reads across chunk boundaries, and selector unregistration upon client disconnect. End-to-end integration tests in `IntegratedMultiClientWorkflowTest` verify concurrent client interactions without selector stalls.
- **Demonstration Evidence:** Terminal output showing `ClassPulse NIO Server listening on port 5000` with multiple clients connecting and disconnecting without spawning thread-per-client overhead.

### 2. TCP Client-Server Communication
- **Implementation:** `com.classpulse.client.network.TcpClient`, `com.classpulse.common.protocol.ProtocolFramer`.
- **How It Works:** Connection-oriented streaming sockets provide reliable in-order byte delivery. `TcpClient` manages socket lifecycle (connect, sendRequest, receiveResponse, disconnect, reconnect) with configurable socket timeouts.
- **How It Was Tested:** `TcpClientTest` verifies request-response correlation, socket timeout handling, server disconnection recovery, and auto-reconnection.
- **Demonstration Evidence:** Lecturer and student consoles communicating with the server over TCP port `5000`.

### 3. Message Framing and Protocol Handling
- **Implementation:** `com.classpulse.common.protocol.ProtocolFramer`, `FrameCodec`, `FrameDecoder`.
- **How It Works:** To prevent TCP stream concatenation and fragmentation bugs, all messages are framed with a 4-byte big-endian length prefix denoting the byte length of the subsequent UTF-8 JSON payload. The decoder buffers incomplete chunks until the full frame arrives. Maximum payload size is capped at 64 KB to defend against resource exhaustion attacks.
- **How It Was Tested:** `FrameCodecTest` verifies fragmented multi-segment reads, multi-message packet splitting, oversized payload rejection, and UTF-8 round-trip encoding.
- **Demonstration Evidence:** Inspection of wire frames showing length header followed by structured JSON messages.

### 4. UDP Heartbeat and Client Status Tracking
- **Implementation:** `com.classpulse.server.udp.UdpHeartbeatServer`, `com.classpulse.server.udp.ClientStatusTracker`, `com.classpulse.client.network.UdpHeartbeatClient`.
- **How It Works:** Connectionless UDP datagrams are transmitted periodically (default 5s) by clients to port `5001`. The server maintains a thread-safe registry of client timestamps. A background reaper sweeps inactive clients; if no heartbeat arrives within 15s, client status transitions from `ONLINE` to `OFFLINE`.
- **How It Was Tested:** `UdpHeartbeatServerTest`, `UdpHeartbeatClientTest`, and `ClientStatusTrackerTest` verify datagram ingestion, timeout transitions, and malformed packet rejection.
- **Demonstration Evidence:** Live server terminal displaying client `ONLINE` status, transitioning to `OFFLINE` 15 seconds after client process termination.

### 5. UDP Multicast Classroom Announcements
- **Implementation:** `com.classpulse.server.multicast.MulticastAnnouncementSender`, `com.classpulse.client.network.MulticastAnnouncementReceiver`.
- **How It Works:** One-to-many datagram transmission over administratively scoped IPv4 group `239.255.42.99:5002` with TTL `1`. Receivers bind to `5002` with `SO_REUSEADDR`, join the multicast group on active network interfaces, and dispatch incoming announcements asynchronously to listeners.
- **How It Was Tested:** `MulticastAnnouncementSenderTest` and `MulticastAnnouncementReceiverTest` test sending datagrams to multiple listeners simultaneously. Automated tests feature routability probing (`canSendMulticast`) to handle environments with OS-level multicast reject routes.
- **Demonstration Evidence:** Sender terminal broadcasting a message that appears simultaneously in two independent receiver terminals.

### 6. Multithreading & Safe Shared State
- **Implementation:** `com.classpulse.server.concurrency.WorkerPool`, `com.classpulse.server.poll.PollResponseState`, `AnswerService`.
- **How It Works:** Decouples the NIO selector thread from CPU-intensive application processing using a bounded `ThreadPoolExecutor` (default 8 worker threads). Shared poll state is protected using `ConcurrentHashMap` for duplicate vote detection (`putIfAbsent`), `AtomicInteger` arrays for vote tallies, and per-poll `ReentrantReadWriteLock` to guarantee consistent result snapshots.
- **How It Was Tested:** `ConcurrentPollIntegrationTest` simulates 30 concurrent student submissions over TCP. `WorkerPoolTest` tests worker task execution and rejection policies. `IntegratedMultiClientWorkflowTest` tests concurrent votes from multiple distinct student clients.
- **Demonstration Evidence:** Results accurately show total votes matching submitted answers with zero lost updates.

### 7. JSSE / TLS Secure Communication
- **Implementation:** `com.classpulse.server.security.TlsServer`, `TlsConfig`, `com.classpulse.client.network.TlsClient`.
- **How It Works:** Uses standard Java JSSE (`SSLContext`, `SSLServerSocket`, `SSLSocket`) on dedicated TCP port `5443` supporting TLSv1.3 and TLSv1.2. Validates certificates using PKCS12 keystores, `KeyManagerFactory`, and `TrustManagerFactory`. Non-TLS connections attempting to connect to the TLS port are rejected during the TLS handshake.
- **How It Was Tested:** `TlsServerTest` and `TlsClientTest` (13 tests) verify TLS 1.3/1.2 negotiation, valid handshake completion, encrypted message round-trips, rejection of plaintext sockets, and rejection of untrusted certificates.
- **Demonstration Evidence:** Console output showing `[TLS Client] Connected securely to localhost:5443 [TLS TLSv1.3 | Cipher: TLS_AES_256_GCM_SHA384]`.

---

## D. Testing Evidence

The following table records the results of the automated integration test suite (`IntegratedMultiClientWorkflowTest`, `NioServerTest`, `ConcurrentPollIntegrationTest`, `TlsServerTest`, `UdpHeartbeatServerTest`):

| Test Scenario | Expected Result | Actual Result | Status |
|---|---|---|---|
| **Server Startup** | Server binds to TCP 5000, initializes NIO selector loop, and starts accepting client channels | Bound to port, selector running, worker pool initialized (`NioServer.start()`) | **VERIFIED (PASS)** |
| **Lecturer Creates Classroom** | Unique 6-character uppercase code generated, lecturer registered in room | Returns `CLASSROOM_CREATED` with code (e.g. `ABC123`) and assigned `lecturerId` | **VERIFIED (PASS)** |
| **Invalid Classroom Join** | Joining nonexistent room is rejected with descriptive error code | Returns `MessageType.ERROR` with code `INVALID_CLASSROOM` | **VERIFIED (PASS)** |
| **Student Joins Classroom** | Student joins valid room, receives confirmation and unique `studentId` | Returns `CLASSROOM_JOINED` with room code, `studentId`, and student display name | **VERIFIED (PASS)** |
| **Multiple Students Connect** | Server concurrently maintains 3+ active client socket connections without stalling | 3 student clients + 1 lecturer client connect and communicate simultaneously | **VERIFIED (PASS)** |
| **Poll Creation** | Multiple-choice poll stored, assigned `pollId`, made available to students | Returns `POLL_CREATED` with `pollId`, question, and confirmed option list | **VERIFIED (PASS)** |
| **Active Poll Retrieval** | Students fetch currently active poll for the classroom | Returns `POLL_CREATED` with matching question and options | **VERIFIED (PASS)** |
| **Concurrent Submissions** | Multiple students submit votes simultaneously; all votes counted accurately | Submissions confirmed with `ANSWER_SUBMITTED` (`status: ACCEPTED`), zero lost votes | **VERIFIED (PASS)** |
| **Duplicate Vote Prevention** | Second submission by same student on same poll is rejected | Returns `MessageType.ERROR` with code `DUPLICATE_ANSWER` | **VERIFIED (PASS)** |
| **Poll Results Calculation** | Lecturer fetches results; counts and percentages match submitted votes | Returns `POLL_RESULTS`: `totalResponses: 3`, Option 1: 2 votes (66.7%), Option 0: 1 vote (33.3%) | **VERIFIED (PASS)** |
| **Client Disconnection** | Abrupt client disconnects handled cleanly without server crash or loop lockup | Server detects EOF, cleans up channel, continues serving active clients | **VERIFIED (PASS)** |
| **UDP Heartbeat** | Periodic UDP packets update presence; missing packets mark client offline | Server tracks client as `ONLINE`, transitions to `OFFLINE` after 15s timeout | **VERIFIED (PASS)** |
| **Multicast Announcement** | One-to-many datagram delivered to all listening group members | Datagram published to `239.255.42.99:5002` received by all active listeners | **VERIFIED (PASS)** |
| **TLS Secure Channel** | TLS handshake negotiates TLSv1.3/TLSv1.2; plaintext connections rejected | Handshake succeeds with valid certs; plaintext connection rejected during handshake | **VERIFIED (PASS)** |

---

## E. Demonstration Evidence

During the live assignment demonstration, the team should capture and present the following terminal outputs and execution evidence:

1. **Successful Maven Multi-Module Build:**
   - *Command:* `mvn clean package`
   - *Evidence:* Clean compilation of `common`, `server`, and `client` modules producing `BUILD SUCCESS`.
2. **Automated Test Suite Execution:**
   - *Command:* `mvn clean test`
   - *Evidence:* Test runner output displaying 158 tests executed across 3 modules with 0 failures and 0 errors.
3. **NIO Central Server Startup:**
   - *Command:* `java -cp server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.server.MainServer 5000`
   - *Evidence:* Log output confirming server listening on port 5000.
4. **Lecturer Classroom Creation:**
   - *Evidence:* Lecturer console creating classroom and displaying the generated 6-character room code.
5. **Multiple Student Connections & Joining:**
   - *Evidence:* Two student console terminals displaying successful join confirmations and assigned student IDs.
6. **Rejection of Invalid Classroom Code:**
   - *Evidence:* Student terminal attempting to join a non-existent code and displaying `[ERROR] [INVALID_CLASSROOM]`.
7. **Poll Creation by Lecturer:**
   - *Evidence:* Lecturer entering question and options, server returning confirmed `pollId`.
8. **Simultaneous Answer Submission:**
   - *Evidence:* Both student consoles submitting answers and receiving `Answer submitted successfully! Status: ACCEPTED`.
9. **Duplicate Vote Rejection:**
   - *Evidence:* Student attempting a second submission on the same poll and receiving `[ERROR] [DUPLICATE_ANSWER]`.
10. **Lecturer Poll Result Breakdown:**
    - *Evidence:* Lecturer console displaying total response count, option vote tallies, and percentage distribution.
11. **UDP Heartbeat & Status Output:**
    - *Evidence:* Server output tracking `student-1 ONLINE`, followed by `OFFLINE` status after stopping the heartbeat client.
12. **UDP Multicast Delivery:**
    - *Evidence:* Multicast sender broadcasting an announcement, simultaneously visible in two separate receiver terminals.
13. **JSSE / TLS Connection Output:**
    - *Evidence:* TLS client terminal confirming secure connection negotiation (`TLSv1.3`, cipher suite, server certificate subject).

---

## F. Limitations and Future Improvements

### Genuine Implementation Limitations
1. **In-Memory Volatile Storage:** All classrooms, polls, and response data reside in RAM (`ConcurrentHashMap`). If the server process terminates, active sessions and historical poll results are lost.
2. **Platform-Specific Multicast Routing:** On macOS hosts connected to certain Wi-Fi networks, the OS routing table rejects the `224.0.0/4` prefix (`RTF_REJECT`), throwing `NoRouteToHostException` unless routed through loopback or a compatible network adapter.
3. **Wi-Fi Client Isolation:** In university or public wireless networks, access point client isolation prevents peer-to-peer and laptop-to-laptop socket traffic, requiring demonstrations across multiple machines to use a private mobile hotspot or wired switch.
4. **Plaintext Transport on Port 5000:** The default NIO selector port (`5000`) communicates over plaintext TCP. Although TLS is fully implemented and demonstrated on port `5443`, the main NIO server does not perform in-line TLS decryption.
5. **Console-Based User Interface:** User interaction is provided via terminal CLI. While lightweight and suitable for network programming evaluation, it lacks graphical visualization.

### Realistic Future Improvements
- **Persistent Storage Adapter:** Integration of a lightweight embedded database (e.g. SQLite / H2) to persist classroom history and poll results across server restarts.
- **In-Line TLS for NIO:** Implementing `SSLEngine` within the non-blocking channel read/write pipeline on the primary NIO selector port.
- **Web-Based Dashboard:** Adding a lightweight HTTP/WebSocket bridge to allow student participation via mobile browser without requiring a Java runtime on student devices.
