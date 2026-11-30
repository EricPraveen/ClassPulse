# ClassPulse

[![CI](https://github.com/EricPraveen/ClassPulse/actions/workflows/ci.yml/badge.svg)](https://github.com/EricPraveen/ClassPulse/actions/workflows/ci.yml)
[![Security](https://github.com/EricPraveen/ClassPulse/actions/workflows/security.yml/badge.svg)](https://github.com/EricPraveen/ClassPulse/actions/workflows/security.yml)

**IN3111 – Network Programming | Group Assignment Starter**

ClassPulse is a lightweight Java client–server classroom polling application. A lecturer creates a classroom and publishes a multiple-choice poll. Students join using a classroom code and submit answers. The server collects responses and calculates the results.

This repository is an **assignment-sized starter**, not a completed application. It provides a Maven multi-module foundation, shared message/model types, package boundaries, and team documentation. The networking features are intentionally left for the five team members to implement.

## Current starter scope

- Java 21
- Maven multi-module build: `common`, `server`, and `client`
- Shared message types and simple domain models
- Planned networking demonstrations:
  - Java NIO central server
  - TCP classroom and polling operations
  - UDP heartbeat/status messages
  - UDP multicast announcements
  - Multithreaded request processing
  - JSSE/TLS secure communication

No database, GUI, cloud service, or external dependency is required for the initial assignment scope. A console-based client is sufficient unless the assignment specification says otherwise.

## Repository structure

```text
ClassPulse/
├── pom.xml
├── common/
│   ├── pom.xml
│   └── src/main/java/com/classpulse/common/
│       ├── model/
│       └── protocol/
├── server/
│   ├── pom.xml
│   └── src/main/java/com/classpulse/server/
│       ├── MainServer.java
│       ├── nio/
│       ├── tcp/
│       ├── udp/
│       ├── multicast/
│       ├── concurrency/
│       ├── security/
│       ├── classroom/
│       └── poll/
├── client/
│   ├── pom.xml
│   └── src/main/java/com/classpulse/client/
│       ├── Main.java
│       ├── network/
│       ├── lecturer/
│       └── student/
└── docs/
```

## Prerequisites

- JDK 21
- Apache Maven 3.9.x (or a compatible Maven 3.x release)
- Git

Check the tools:

```bash
java -version
mvn -version
git --version
```

## Build

Run Maven from the **ClassPulse project root**, the directory containing the parent `pom.xml`:

```bash
mvn clean install
```

The parent POM builds all three modules in dependency order. A successful build verifies compilation and module wiring; it does **not** prove that the network features work end-to-end.

## Run Configuration & Component Execution

Build all modules before running:

```bash
mvn clean package
```

### 1. Central NIO Server (TCP 5000)
Runs the Java NIO non-blocking central server with worker pool request execution:
```bash
# macOS / Linux:
java -cp server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.server.MainServer 5000

# Windows PowerShell:
java -cp "server\target\server-1.0-SNAPSHOT.jar;common\target\common-1.0-SNAPSHOT.jar" com.classpulse.server.MainServer 5000
```

### 2. Lecturer Console Client
Interactive console for lecturers to create classrooms, publish polls, and view live results:
```bash
# Direct CLI launch:
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.lecturer.LecturerMain 127.0.0.1 5000

# Or via client role selector:
java -jar client/target/client-1.0-SNAPSHOT.jar --lecturer
```

### 3. Student Console Client
Interactive console for students to join classrooms, view polls, and submit votes:
```bash
# Direct CLI launch:
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.student.StudentMain 127.0.0.1 5000

# Or via client role selector:
java -jar client/target/client-1.0-SNAPSHOT.jar --student
```

### 4. UDP Heartbeat & Client Status Monitor (UDP 5001)
Tracks client connection health via periodic UDP datagrams:
```bash
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"

# Server:
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.udp.UdpHeartbeatServerMain 5001 15

# Client (run in separate terminals):
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.UdpHeartbeatClientMain student-1 127.0.0.1 5001 5
```

### 5. UDP Multicast Announcements (239.255.42.99:5002)
Broadcasts classroom announcements one-to-many:
```bash
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"

# Receivers (start 2 or more in separate terminals):
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.MulticastAnnouncementReceiverMain 239.255.42.99 5002

# Sender:
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.multicast.MulticastAnnouncementSenderMain 239.255.42.99 5002 1
```

### 6. JSSE / TLS Secure Communication (TCP 5443)
Encrypted client-server channel with TLSv1.3 and TLSv1.2:
```bash
# Start TLS Server:
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.security.TlsServerMain 5443 server.p12 changeit

# Connect TLS Client:
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.TlsClientMain 127.0.0.1 5443 server.p12 changeit
```

---

## Networking Concepts Verification Matrix

| Concept | Implementation Classes | Protocol & Port | Test Suite Evidence |
|---|---|---|---|
| **Java NIO** | `NioServer`, `ClientConnection`, `FrameDecoder` | Non-blocking TCP (`5000`) | `NioServerTest`, `IntegratedMultiClientWorkflowTest` |
| **TCP** | `TcpClient`, `ProtocolFramer`, `LecturerClient`, `StudentClient` | Length-prefixed TCP (`5000`) | `TcpClientTest`, `PollIntegrationTest`, `IntegratedMultiClientWorkflowTest` |
| **UDP** | `UdpHeartbeatServer`, `UdpHeartbeatClient`, `ClientStatusTracker` | UDP Datagram (`5001`) | `UdpHeartbeatServerTest`, `UdpHeartbeatClientTest`, `ClientStatusTrackerTest` |
| **Multicast** | `MulticastAnnouncementSender`, `MulticastAnnouncementReceiver` | UDP Multicast (`239.255.42.99:5002`, TTL 1) | `MulticastAnnouncementSenderTest`, `MulticastAnnouncementReceiverTest` |
| **Multithreading** | `WorkerPool`, `PollResponseState`, `AnswerService` | Bounded ThreadPool & Locks | `WorkerPoolTest`, `PollResponseStateTest`, `ConcurrentPollIntegrationTest` |
| **JSSE / TLS** | `TlsServer`, `TlsClient`, `TlsConfig` | TLSv1.3 / TLSv1.2 (`5443`) | `TlsServerTest`, `TlsClientTest` |

---

## Known Limitations & Environment Requirements

1. **UDP Multicast Routing on macOS:** On macOS connected to Wi-Fi, the kernel routing table may reject the `224.0.0/4` multicast prefix with `RTF_REJECT` (`!`), throwing `NoRouteToHostException`. Automated test suites dynamically probe routability (`canSendMulticast`) and skip cleanly without failing when host routing blocks multicast.
2. **Wi-Fi Client Isolation:** Public and university Wi-Fi networks frequently block multicast and inter-client traffic. Cross-machine demonstrations should use wired LANs, loopback (`127.0.0.1`), or mobile hotspots.
3. **Firewall Access:** Ensure inbound UDP `5001`, `5002` and TCP `5000`, `5443` are allowed when running across physical machines.

---

## Team responsibilities

See [`docs/team-responsibilities.md`](docs/team-responsibilities.md). The proposed split is:

1. Java NIO central server
2. TCP classroom and polling functionality
3. UDP heartbeat and multicast announcements
4. Multithreading and concurrency
5. JSSE/TLS security

Agree on shared APIs and message formats before parallel implementation. All members should work against the same central server and shared `common` module.

## Key documents

- [Project context](docs/project-context.md)
- [Architecture](docs/architecture.md)
- [Communication protocol](docs/communication-protocol.md)
- [Team responsibilities](docs/team-responsibilities.md)
- [Setup guide](docs/setup-guide.md)
- [TLS setup guide](docs/tls-setup.md)
- [Roadmap](ROADMAP.md)
- [Task tracker](TASKS.md)
- [Decision log](DECISIONS.md)
- [Contribution guide](CONTRIBUTING.md)

## Task status convention

- `[ ] TODO` – not started
- `[-] IN PROGRESS` – currently being worked on
- `[x] DONE` – implemented and checked
- `[!] BLOCKED` – cannot proceed; explain why

Update `TASKS.md` when work starts or finishes. Mark a task done only after the relevant check has passed.

## License

No license has been selected. Do not assume the project is open source until the group chooses one.
