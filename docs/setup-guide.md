# Setup Guide – ClassPulse

## Requirements

- JDK 21
- Apache Maven 3.9+
- Git

## Verify Installation

```bash
java -version
mvn -version
git --version
```

## Open the Project

Open the `ClassPulse/` repository root in your IDE or terminal. It contains the root parent `pom.xml`.

## Build

Build all three multi-module packages from the repository root:

```bash
mvn clean install
```

To run all unit and integration tests across common, server, and client:

```bash
mvn clean test
```

---

## Run Configuration & Component Execution

ClassPulse provides multiple executable entry points demonstrating all 6 networking concepts.
When running individual jar files, ensure dependent module jars are included in the classpath (`:` on macOS/Linux, `;` on Windows).

### 1. Central Java NIO Server (`server` module)
Starts the high-performance non-blocking NIO server with an event-driven selector loop and worker thread pool on TCP port `5000`:

```bash
# macOS / Linux:
java -cp server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.server.MainServer 5000

# Windows PowerShell:
java -cp "server\target\server-1.0-SNAPSHOT.jar;common\target\common-1.0-SNAPSHOT.jar" com.classpulse.server.MainServer 5000
```

### 2. Lecturer Console (`client` module)
Interactive console for lecturers to create classrooms, publish multiple-choice polls, and monitor real-time vote totals:

```bash
# Direct CLI launch:
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.lecturer.LecturerMain 127.0.0.1 5000

# Or via client role selector:
java -jar client/target/client-1.0-SNAPSHOT.jar --lecturer
```

### 3. Student Console (`client` module)
Interactive console for students to join an active classroom via code, view active polls, and submit answers:

```bash
# Direct CLI launch:
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.student.StudentMain 127.0.0.1 5000

# Or via client role selector:
java -jar client/target/client-1.0-SNAPSHOT.jar --student
```

---

## Multi-Client Classroom Polling Demonstration Workflow

Follow these steps to demonstrate the complete integrated multi-client workflow with 1 lecturer and 2+ student clients:

### Step 1: Start the Central NIO Server
Open **Terminal 1** and start the server:
```bash
java -cp server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.server.MainServer 5000
```
*Expected output:* `ClassPulse NIO Server listening on port 5000`

### Step 2: Start the Lecturer Client
Open **Terminal 2** and start the Lecturer Console:
```bash
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.lecturer.LecturerMain 127.0.0.1 5000
```
1. Select menu option `1. Create Classroom`.
2. Enter lecturer name (e.g. `Prof. Tanenbaum`).
3. Note the generated 6-character classroom code (e.g. `ABC123`).
4. Select menu option `2. Create Poll`.
5. Enter question: `What is non-blocking I/O?`.
6. Enter options:
   - `Option 1: Thread-per-connection`
   - `Option 2: Single-threaded selector multiplexing`
   - `Option 3: Blocking socket calls`
   - Type `done` to finish options.
7. Note the generated `pollId`.

### Step 3: Connect Student Client 1
Open **Terminal 3** and start Student Console 1:
```bash
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.student.StudentMain 127.0.0.1 5000
```
1. Enter student name: `Alice`.
2. Select option `1. Join Classroom` and enter the code (`ABC123`).
3. Confirmation message is displayed with assigned `studentId`.
4. Select option `2. View Active Poll` to verify poll question and options.
5. Select option `3. Submit Answer` and vote for option `2` (`Single-threaded selector multiplexing`).

### Step 4: Connect Student Client 2 (Concurrent Client)
Open **Terminal 4** and start Student Console 2:
```bash
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.student.StudentMain 127.0.0.1 5000
```
1. Enter student name: `Bob`.
2. Test error handling: Attempt to join an invalid classroom code (`INVALID999`).
   - *Expected output:* `[ERROR] Join classroom failed: Classroom does not exist: INVALID999 [INVALID_CLASSROOM]`
3. Join the valid classroom (`ABC123`).
4. Select option `3. Submit Answer` and vote for option `2`.

### Step 5: Verify Duplicate Vote Prevention
In **Terminal 3 (Alice)**:
1. Attempt to submit an answer again to the same poll.
2. *Expected output:* `[ERROR] Submit answer failed: Student has already answered poll [DUPLICATE_ANSWER]`

### Step 6: Lecturer Views Real-Time Results
In **Terminal 2 (Lecturer)**:
1. Select option `3. View Poll Results`.
2. Enter the active `pollId`.
3. *Expected output:*
   - Total responses: `2`
   - Option 2: `2 votes (100.0%)`
   - Option 1: `0 votes (0.0%)`
   - Option 3: `0 votes (0.0%)`

### Step 7: Disconnection & Server Stability
1. Type `exit` in both student terminals and the lecturer terminal.
2. In Terminal 1 (Server), observe that all client socket disconnects are handled cleanly without crashing or interrupting the NIO selector loop.

---

## UDP & Multicast Demonstrations

### 4. UDP Heartbeat & Client Health Monitoring (`server` & `client` modules)

The UDP heartbeat mechanism monitors client liveness independently of the TCP byte stream on **UDP port `5001`** (default heartbeat interval `5s`, offline timeout `15s`).

#### Start the UDP Heartbeat Server:
```bash
# macOS / Linux:
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.udp.UdpHeartbeatServerMain 5001 15

# Windows PowerShell:
$gson = "$env:USERPROFILE\.m2\repository\com\google\code\gson\gson\2.11.0\gson-2.11.0.jar"
java -cp "server\target\server-1.0-SNAPSHOT.jar;common\target\common-1.0-SNAPSHOT.jar;$gson" com.classpulse.server.udp.UdpHeartbeatServerMain 5001 15
```

#### Start UDP Heartbeat Clients:
```bash
# Client 1:
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.UdpHeartbeatClientMain student-1 127.0.0.1 5001 5

# Client 2 (in a separate terminal):
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.UdpHeartbeatClientMain student-2 127.0.0.1 5001 5
```

Observe in the server terminal that `student-1` and `student-2` transition to `ONLINE`. Terminate `student-1` (Ctrl+C), wait 15 seconds, and observe status transition to `OFFLINE`.

---

### 5. UDP Multicast Classroom Announcements (`server` & `client` modules)

Broadcasts announcements one-to-many to all listening clients on administratively scoped group **`239.255.42.99`**, **UDP port `5002`**, **TTL `1`**.

#### Start Two or More Multicast Receivers:
In Terminal A and Terminal B:
```bash
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.MulticastAnnouncementReceiverMain 239.255.42.99 5002
```

#### Start the Multicast Sender:
In Terminal C:
```bash
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.multicast.MulticastAnnouncementSenderMain 239.255.42.99 5002 1
```
Enter a classroom code (e.g. `ABC123`), sender name, and announcement text. Both receivers will immediately display the received datagram announcement.

---

## 6. JSSE / TLS Secure Communication (`server` & `client` modules)

Demonstrates encrypted, authenticated client-server communication using Java Secure Socket Extension (JSSE) with TLSv1.3 and TLSv1.2 on TCP port `5443`.

See [`docs/tls-setup.md`](tls-setup.md) for full certificate generation commands and truststore details.

#### Generate Test Keystore:
```bash
keytool -genkeypair -alias server-key -keyalg RSA -keysize 2048 -validity 365 \
  -keystore server.p12 -storetype PKCS12 -storepass changeit -keypass changeit \
  -dname "CN=localhost, OU=ClassPulse, O=University, L=Colombo, C=LK" \
  -ext "SAN=DNS:localhost,IP:127.0.0.1"
```

#### Start TLS Server:
```bash
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.security.TlsServerMain 5443 server.p12 changeit
```

#### Connect TLS Client:
```bash
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.TlsClientMain 127.0.0.1 5443 server.p12 changeit
```

---

## Port Summary

| Port / Protocol | Transport | Purpose | Default Group / Host |
|---|---|---|---|
| **`5000 / TCP`** | TCP (Framed) | Central NIO Server (Classroom & Poll operations) | `127.0.0.1` |
| **`5001 / UDP`** | UDP Datagram | Client Status & Heartbeat Monitor | `127.0.0.1` |
| **`5002 / UDP`** | UDP Multicast | One-to-Many Classroom Announcements | `239.255.42.99` (TTL 1) |
| **`5443 / TCP`** | TLSv1.3 / TLSv1.2 | Secure Client-Server Channel (JSSE) | `127.0.0.1` |

---

## Network Environment Constraints & Known Limitations

1. **UDP Multicast on macOS / Campus Wi-Fi:**
   - On macOS systems connected to certain Wi-Fi networks, the host OS routing table may apply `RTF_REJECT` (`!`) to the IPv4 multicast prefix `224.0.0/4`, causing `java.net.NoRouteToHostException` when sending datagrams over external interfaces.
   - Automated tests utilize `Assumptions.assumeTrue(...)` with pre-flight routability probes (`canSendMulticast`), running cleanly on supported platforms (such as Linux CI) while gracefully skipping without false failures on hosts with reject routes.
   - In manual demonstrations, explicitly specify the loopback or a supported interface if your local network blocks multicast routing.
2. **Campus / Public Wi-Fi Client Isolation:**
   - Many educational and corporate Wi-Fi access points enable AP client isolation and filter IGMP/multicast packets between wireless devices. For cross-machine demonstrations, connect both machines to a mobile hotspot or wired switch.
3. **OS Firewalls:**
   - When running across multiple machines, ensure TCP ports `5000` and `5443`, and UDP ports `5001` and `5002` are allowed through Windows Defender Firewall, macOS Application Firewall, or Linux `ufw`.
4. **JSSE / TLS Self-Signed Certificates:**
   - In development and demonstration environments using self-signed certificates, clients must have the server certificate imported into their truststore or specify the server PKCS12 keystore as a truststore.
