# ClassPulse

[![CI](https://github.com/EricPraveen/ClassPulse/actions/workflows/ci.yml/badge.svg)](https://github.com/EricPraveen/ClassPulse/actions/workflows/ci.yml)
[![Security](https://github.com/EricPraveen/ClassPulse/actions/workflows/security.yml/badge.svg)](https://github.com/EricPraveen/ClassPulse/actions/workflows/security.yml)

**IN3111 – Network Programming | University Group Assignment**

ClassPulse is a high-performance Java client–server classroom polling application designed to demonstrate core network programming concepts. A lecturer creates a virtual classroom and publishes multiple-choice polls. Students join using an auto-generated 6-character room code, retrieve the active poll, and submit answers in real time. The central server aggregates responses, enforces single-submission integrity, and calculates poll results.

---

## Key Features

- **Centralized Java NIO Central Server:** Single-threaded non-blocking selector loop managing concurrent client connections without thread-per-connection bottlenecks.
- **Lecturer Console Workflow:**
  - Create classrooms and receive generated 6-character uppercase join codes.
  - Author and publish multiple-choice polls (minimum 2 options).
  - Retrieve real-time poll results, including total response counts, option distributions, and percentage breakdowns.
- **Student Console Workflow:**
  - Connect and join active classrooms via join code.
  - Safe error handling for nonexistent classrooms (`INVALID_CLASSROOM`).
  - Retrieve active poll questions and options.
  - Submit answers with server-side duplicate vote prevention (`DUPLICATE_ANSWER`).
- **UDP Heartbeat & Presence Tracking:** Lightweight client liveness monitoring over UDP datagrams with automatic `ONLINE`/`OFFLINE` state transitions.
- **UDP Multicast Classroom Announcements:** One-to-many datagram broadcast (`239.255.42.99:5002`) for urgent classroom notices and poll notifications.
- **Multithreading & Concurrency:** Request processing decoupled from the NIO selector loop using a bounded worker pool (`WorkerPool`) and thread-safe poll state (`PollResponseState`).
- **Transport Layer Security (JSSE / TLS):** Encrypted client-server channel supporting TLSv1.3 and TLSv1.2 with PKCS12 keystores and mutual hostname verification.

---

## Technologies Used

- **Language:** Java 21 (LTS)
- **Build System:** Apache Maven 3.9+ (Multi-module reactor)
- **Non-Blocking I/O:** Java NIO (`Selector`, `ServerSocketChannel`, `SocketChannel`, `ByteBuffer`)
- **Transport Protocols:** TCP (length-prefixed framing), UDP (`DatagramSocket`), Multicast (`MulticastSocket`)
- **Concurrency:** `ThreadPoolExecutor`, `ConcurrentHashMap`, `AtomicInteger`, `ReentrantReadWriteLock`, `CountDownLatch`
- **Security:** Java Secure Socket Extension (JSSE), TLS 1.3 / 1.2, PKCS12 keystores, X.509 certificates
- **Serialization:** Google Gson 2.11.0 (JSON envelope payloads)
- **Testing:** JUnit 5 (158 passing unit and integration tests)

---

## Prerequisites

- **Java Development Kit (JDK):** Version 21 or later
- **Apache Maven:** Version 3.9.x or later
- **Git:** Version 2.x or later

Verify tool installations:

```bash
java -version
mvn -version
git --version
```

---

## Repository & Module Structure

```text
ClassPulse/
├── pom.xml                                   # Root parent POM (manages build and dependencies)
├── common/                                   # Shared models and protocol definitions
│   ├── pom.xml
│   └── src/main/java/com/classpulse/common/
│       ├── model/                            # Classroom, Poll, Answer, User domain models
│       └── protocol/                         # Message envelopes, FrameCodec, ProtocolFramer
├── server/                                   # Central server implementation
│   ├── pom.xml
│   └── src/main/java/com/classpulse/server/
│       ├── MainServer.java                   # Primary server entrypoint (port 5000)
│       ├── nio/                              # Java NIO non-blocking server and selector loop
│       ├── classroom/                        # In-memory classroom management
│       ├── poll/                             # Poll authoring, answer services, thread-safe state
│       ├── concurrency/                      # WorkerPool bounded thread executor
│       ├── udp/                              # UDP heartbeat server and client status tracker
│       ├── multicast/                        # UDP multicast announcement publisher
│       └── security/                         # JSSE/TLS secure server (port 5443)
├── client/                                   # Client transport and interactive console applications
│   ├── pom.xml
│   └── src/main/java/com/classpulse/client/
│       ├── Main.java                         # Interactive client launcher (--lecturer / --student)
│       ├── network/                          # TcpClient, UdpHeartbeatClient, MulticastReceiver, TlsClient
│       ├── lecturer/                         # LecturerClient and LecturerConsoleApp
│       └── student/                          # StudentClient and StudentConsoleApp
└── docs/                                     # Architecture, protocol, setup, and submission reports
```

---

## Clone & Build

Clone the repository and build all modules from the project root:

```bash
git clone https://github.com/EricPraveen/ClassPulse.git
cd ClassPulse
mvn clean package
```

To run the complete automated test suite (158 tests):

```bash
mvn clean test
```

---

## Quick Start: Multi-Client Classroom Polling Demonstration

The core polling demonstration runs with 1 central NIO server, 1 lecturer client, and 2 or more student clients.

### 1. Start the Central NIO Server
Listens on TCP port `5000` by default:

```bash
# macOS / Linux:
java -cp server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.server.MainServer 5000

# Windows PowerShell:
java -cp "server\target\server-1.0-SNAPSHOT.jar;common\target\common-1.0-SNAPSHOT.jar" com.classpulse.server.MainServer 5000
```
*Console output:* `ClassPulse NIO Server listening on port 5000`

### 2. Start the Lecturer Console
In a second terminal, launch the lecturer interface:

```bash
# Direct CLI launch:
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.lecturer.LecturerMain 127.0.0.1 5000

# Or via client role selector:
java -jar client/target/client-1.0-SNAPSHOT.jar --lecturer
```

**Lecturer Actions:**
1. Choose option `1. Create Classroom` and enter your name (e.g. `Prof. Tanenbaum`). Note the generated 6-character room code (e.g. `NET101`).
2. Choose option `2. Create Poll`. Enter a question (e.g. `Which transport protocol guarantees in-order delivery?`) and answer options (e.g. `UDP`, `TCP`, `IP`, `DNS`, then type `done`). Note the returned `pollId`.

### 3. Start Student Client 1 (Alice)
In a third terminal:

```bash
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.student.StudentMain 127.0.0.1 5000
```
1. Enter display name: `Alice`.
2. Choose option `1. Join Classroom` and enter the code `NET101`.
3. Choose option `2. View Active Poll` to inspect the question.
4. Choose option `3. Submit Answer` and vote for option `2` (`TCP`).

### 4. Start Student Client 2 (Bob)
In a fourth terminal:

```bash
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.student.StudentMain 127.0.0.1 5000
```
1. Enter display name: `Bob`.
2. Attempt invalid room join (e.g. `BAD999`) -> verify `[ERROR] [INVALID_CLASSROOM]`.
3. Join valid room `NET101`.
4. Vote for option `2` (`TCP`).

### 5. Verify Duplicate Vote Prevention
In Alice's terminal, attempt to vote again on the same poll:
- *Result:* Server returns `[ERROR] [DUPLICATE_ANSWER]` (`Student has already answered poll`).

### 6. View Results
In the Lecturer terminal:
- Choose option `3. View Poll Results` and enter the `pollId`.
- Displays total response count (`2`) and option breakdown (`Option 2 (TCP): 2 votes (100.0%)`).

---

## Independent Networking Demonstrations

ClassPulse provides standalone runners for UDP, multicast, and TLS features. When running standalone classes, ensure the Gson dependency is included on the classpath.

### UDP Heartbeat Monitor (UDP 5001)

Tracks client health via periodic 5-second UDP datagrams. Clients missing for 15 seconds are marked offline.

```bash
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"

# Server (Terminal 1):
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.udp.UdpHeartbeatServerMain 5001 15

# Client (Terminal 2):
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.UdpHeartbeatClientMain student-1 127.0.0.1 5001 5
```

### UDP Multicast Announcements (239.255.42.99:5002)

Publishes one-to-many announcements across a local subnet with TTL `1`.

```bash
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"

# Receiver 1 (Terminal 1) & Receiver 2 (Terminal 2):
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.MulticastAnnouncementReceiverMain 239.255.42.99 5002

# Sender (Terminal 3):
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.multicast.MulticastAnnouncementSenderMain 239.255.42.99 5002 1
```

### JSSE / TLS Secure Communication (TCP 5443)

Provides encrypted communication with TLSv1.3 and TLSv1.2 using PKCS12 keystores.

```bash
# 1. Generate self-signed test keystore:
keytool -genkeypair -alias server-key -keyalg RSA -keysize 2048 -validity 365 \
  -keystore server.p12 -storetype PKCS12 -storepass changeit -keypass changeit \
  -dname "CN=localhost, OU=ClassPulse, O=University, L=Colombo, C=LK" \
  -ext "SAN=DNS:localhost,IP:127.0.0.1"

# 2. Start TLS Server:
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.security.TlsServerMain 5443 server.p12 changeit

# 3. Connect TLS Client:
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.TlsClientMain 127.0.0.1 5443 server.p12 changeit
```

---

## Networking Concepts Verification Matrix

| Concept | Implementation Classes | Protocol & Port | Test Suite Evidence |
|---|---|---|---|
| **Java NIO** | `NioServer`, `ClientConnection`, `FrameDecoder` | Non-blocking TCP (`5000`) | `NioServerTest`, `IntegratedMultiClientWorkflowTest` |
| **TCP Transport** | `TcpClient`, `ProtocolFramer`, `LecturerClient`, `StudentClient` | Length-prefixed TCP (`5000`) | `TcpClientTest`, `PollIntegrationTest`, `IntegratedMultiClientWorkflowTest` |
| **UDP** | `UdpHeartbeatServer`, `UdpHeartbeatClient`, `ClientStatusTracker` | UDP Datagram (`5001`) | `UdpHeartbeatServerTest`, `UdpHeartbeatClientTest`, `ClientStatusTrackerTest` |
| **Multicast** | `MulticastAnnouncementSender`, `MulticastAnnouncementReceiver` | UDP Multicast (`239.255.42.99:5002`, TTL 1) | `MulticastAnnouncementSenderTest`, `MulticastAnnouncementReceiverTest` |
| **Multithreading** | `WorkerPool`, `PollResponseState`, `AnswerService` | Bounded ThreadPool & Locks | `WorkerPoolTest`, `PollResponseStateTest`, `ConcurrentPollIntegrationTest` |
| **JSSE / TLS** | `TlsServer`, `TlsClient`, `TlsConfig` | TLSv1.3 / TLSv1.2 (`5443`) | `TlsServerTest`, `TlsClientTest` |

---

## Port Allocation Summary

| Port / Protocol | Transport | Purpose | Default Host / Group |
|---|---|---|---|
| **`5000 / TCP`** | TCP (Length-Prefixed) | Central NIO Server (Classroom & Polling) | `127.0.0.1` |
| **`5001 / UDP`** | UDP Datagram | Client Heartbeat & Status Tracker | `127.0.0.1` |
| **`5002 / UDP`** | UDP Multicast | One-to-Many Classroom Announcements | `239.255.42.99` (TTL 1) |
| **`5443 / TCP`** | TLSv1.3 / TLSv1.2 | JSSE Secure Communication Channel | `127.0.0.1` |

---

## Known Limitations & Environment Requirements

1. **UDP Multicast Routing on macOS:** On macOS hosts connected to certain Wi-Fi networks, the kernel routing table applies `RTF_REJECT` (`!`) to prefix `224.0.0/4`, causing `NoRouteToHostException`. Automated test suites dynamically probe routability (`canSendMulticast`) and skip cleanly without failing when host routing blocks multicast. In manual demos on macOS, use loopback or a mobile hotspot.
2. **Campus Wi-Fi Client Isolation:** University and public Wi-Fi networks frequently filter multicast (IGMP) and inter-client traffic. Cross-machine demonstrations should use a mobile hotspot, wired switch, or run all instances on localhost.
3. **OS Firewalls:** Allow inbound traffic on TCP `5000`, `5443` and UDP `5001`, `5002` if running across separate physical machines.

---

## Key Documentation Index

- [Setup Guide](docs/setup-guide.md): Comprehensive installation, execution, and troubleshooting procedures.
- [Architecture](docs/architecture.md): Technical architecture, sequence diagrams, and concurrency design.
- [Communication Protocol](docs/communication-protocol.md): Length-prefixed framing and JSON payload specifications.
- [Assignment Report Evidence](docs/assignment-report-evidence.md): Technical explanations, verified test results, and demonstration evidence.
- [Submission Checklist](docs/submission-checklist.md): University assignment handover checklist.
- [Team Responsibilities](docs/team-responsibilities.md): Five-member responsibility matrix and coordination requirements.
- [TLS Setup Guide](docs/tls-setup.md): Certificate generation, truststores, and JSSE setup.
- [Task Tracker](TASKS.md) & [Roadmap](ROADMAP.md): Project development milestones and completion status.
- [Decision Log](DECISIONS.md): Architectural decisions and rationale.
