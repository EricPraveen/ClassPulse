# Setup & Execution Guide – ClassPulse

A comprehensive, step-by-step guide for setting up, building, running, and demonstrating all components of the **ClassPulse** network programming system.

---

## 1. Installing and Checking Java 21

ClassPulse requires **Java 21 (LTS)** or higher.

### Check Current Java Version
```bash
java -version
javac -version
```
*Expected output:*
```text
openjdk version "21.0.x" ...
javac 21.0.x
```

### Installation Instructions
- **macOS (via Homebrew):**
  ```bash
  brew install openjdk@21
  sudo ln -sfn $(brew --prefix openjdk@21)/libexec/openjdk.jdk /Library/Java/JavaVirtualMachines/openjdk-21.jdk
  ```
- **Ubuntu / Debian Linux:**
  ```bash
  sudo apt update
  sudo apt install openjdk-21-jdk
  ```
- **Windows (via Chocolatey or Winget):**
  ```powershell
  winget install EclipseAdoptium.Temurin.21.JDK
  # or
  choco install openjdk21
  ```
Ensure your `JAVA_HOME` environment variable points to the JDK 21 installation directory.

---

## 2. Installing and Checking Maven

ClassPulse uses **Apache Maven 3.9+** to manage its multi-module build reactor (`common`, `server`, `client`).

### Check Maven Version
```bash
mvn -version
```
*Expected output:*
```text
Apache Maven 3.9.x ...
Java version: 21.0.x ...
```

### Installation Instructions
- **macOS:** `brew install maven`
- **Linux:** `sudo apt install maven`
- **Windows:** `winget install Apache.Maven` or `choco install maven`

---

## 3. Cloning the Repository

Clone the project from GitHub and navigate to the project root:

```bash
git clone https://github.com/EricPraveen/ClassPulse.git
cd ClassPulse
```

Confirm that you are in the directory containing the root parent `pom.xml`:
```bash
ls -la pom.xml
```

---

## 4. Building All Maven Modules

Run Maven from the root directory to compile, test, and package all three modules in reactor dependency order (`common` → `server` → `client`):

```bash
mvn clean package
```

To run the complete automated test suite (158 unit and integration tests):

```bash
mvn clean test
```

A successful build produces three primary artifact JAR files:
- `common/target/common-1.0-SNAPSHOT.jar`
- `server/target/server-1.0-SNAPSHOT.jar`
- `client/target/client-1.0-SNAPSHOT.jar`

---

## 5. Running the Central Server

The central server uses non-blocking Java NIO channels (`ServerSocketChannel`, `SocketChannel`, `Selector`) and delegates client request processing to a bounded worker thread pool (`WorkerPool`). By default, it listens on TCP port `5000`.

### Launch Command
- **macOS / Linux:**
  ```bash
  java -cp server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.server.MainServer 5000
  ```
- **Windows PowerShell:**
  ```powershell
  java -cp "server\target\server-1.0-SNAPSHOT.jar;common\target\common-1.0-SNAPSHOT.jar" com.classpulse.server.MainServer 5000
  ```
*Expected console output:*
```text
ClassPulse NIO Server listening on port 5000
```

---

## 6. Running the Lecturer Client

Open a new terminal window to start the interactive lecturer console:

- **macOS / Linux:**
  ```bash
  java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.lecturer.LecturerMain 127.0.0.1 5000
  ```
- **Windows PowerShell:**
  ```powershell
  java -cp "client\target\client-1.0-SNAPSHOT.jar;common\target\common-1.0-SNAPSHOT.jar" com.classpulse.client.lecturer.LecturerMain 127.0.0.1 5000
  ```

Alternatively, launch using the role selector:
```bash
java -jar client/target/client-1.0-SNAPSHOT.jar --lecturer
```

---

## 7. Running Multiple Student Clients

Open separate terminal windows for each participating student:

### Student 1 (Alice):
```bash
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.student.StudentMain 127.0.0.1 5000
```
Enter display name: `Alice`.

### Student 2 (Bob):
```bash
java -cp client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.client.student.StudentMain 127.0.0.1 5000
```
Enter display name: `Bob`.

---

## 8. Testing Classroom Creation and Joining

### In Lecturer Console:
1. Select menu option `1. Create Classroom`.
2. Enter lecturer name: `Prof. Tanenbaum`.
3. The server assigns and displays a unique 6-character uppercase code (e.g. `ABC123`) and assigned `lecturerId`.

### In Student Consoles:
1. In Student 2's terminal (Bob), test invalid classroom handling:
   - Select option `1. Join Classroom`.
   - Enter invalid code: `NON999`.
   - *Result:* `[ERROR] Join classroom failed: Classroom does not exist: NON999 [INVALID_CLASSROOM]`. The connection remains healthy.
2. In Student 1 (Alice) and Student 2 (Bob):
   - Select option `1. Join Classroom` and enter the valid code `ABC123`.
   - *Result:* `Classroom joined successfully!` with assigned `studentId`.

---

## 9. Creating a Poll and Submitting Answers

### In Lecturer Console:
1. Select menu option `2. Create Poll`.
2. Enter question: `Which transport protocol guarantees in-order byte stream delivery?`.
3. Enter answer options:
   - `Option 1: UDP`
   - `Option 2: TCP`
   - `Option 3: IP`
   - `Option 4: DNS`
   - Type `done` to complete authoring.
4. The server creates the poll and outputs the assigned `pollId`.

### In Student Consoles:
1. Select menu option `2. View Active Poll` to verify question and options.
2. In Student 1 (Alice):
   - Select option `3. Submit Answer`.
   - Enter choice index: `2` (`TCP`).
   - *Result:* `Answer submitted successfully! Status: ACCEPTED`.
3. In Student 2 (Bob):
   - Select option `3. Submit Answer`.
   - Enter choice index: `2` (`TCP`).
   - *Result:* `Answer submitted successfully! Status: ACCEPTED`.
4. **Test Duplicate Vote Prevention:**
   - In Student 1 (Alice), attempt option `3. Submit Answer` again for the same poll.
   - *Result:* `[ERROR] Submit answer failed: Student has already answered poll [DUPLICATE_ANSWER]`.

---

## 10. Viewing Poll Results

### In Lecturer Console:
1. Select menu option `3. View Poll Results`.
2. Enter the active `pollId`.
3. *Displayed results:*
   ```text
   ==================================================
                      Poll Results
   ==================================================
   Question: Which transport protocol guarantees in-order byte stream delivery?
   Total Responses: 2
   --------------------------------------------------
   [0] UDP: 0 votes (0.0%)
   [1] TCP: 2 votes (100.0%)
   [2] IP: 0 votes (0.0%)
   [3] DNS: 0 votes (0.0%)
   ==================================================
   ```

---

## 11. Testing UDP Heartbeat & Multicast Features

### A. UDP Heartbeat & Client Health Monitoring (Port 5001)
Tracks client connection health via periodic 5-second UDP datagrams. Clients missing for 15 seconds are transitioned from `ONLINE` to `OFFLINE`.

```bash
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"

# Terminal 1 – Start Heartbeat Server:
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.udp.UdpHeartbeatServerMain 5001 15

# Terminal 2 – Start Heartbeat Client 1:
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.UdpHeartbeatClientMain student-1 127.0.0.1 5001 5

# Terminal 3 – Start Heartbeat Client 2:
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.UdpHeartbeatClientMain student-2 127.0.0.1 5001 5
```
1. Observe the server displaying both `student-1` and `student-2` as `ONLINE`.
2. Terminate Client 1 (Ctrl+C). Wait 15 seconds.
3. Observe the server status table transitioning `student-1` to `OFFLINE`.

### B. UDP Multicast Announcements (239.255.42.99:5002)
Broadcasts urgent notices one-to-many across the local subnet.

```bash
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"

# Terminals 1 & 2 – Start Multicast Receivers:
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.MulticastAnnouncementReceiverMain 239.255.42.99 5002

# Terminal 3 – Start Multicast Sender:
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.multicast.MulticastAnnouncementSenderMain 239.255.42.99 5002 1
```
1. In the sender terminal, enter classroom code `ABC123`, sender `Prof. Tanenbaum`, and message `Pop quiz starts in 3 minutes!`.
2. Confirm that **both** receiver terminals immediately print the announcement datagram.

---

## 12. Running with JSSE / TLS Secure Communication

Demonstrates authenticated, encrypted client-server communication using TLSv1.3 and TLSv1.2 on dedicated TCP port `5443`.

### Step 1: Generate Self-Signed Development Keystore
```bash
keytool -genkeypair -alias server-key -keyalg RSA -keysize 2048 -validity 365 \
  -keystore server.p12 -storetype PKCS12 -storepass changeit -keypass changeit \
  -dname "CN=localhost, OU=ClassPulse, O=University, L=Colombo, C=LK" \
  -ext "SAN=DNS:localhost,IP:127.0.0.1"
```

### Step 2: Start TLS Server
```bash
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"
java -cp "server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.server.security.TlsServerMain 5443 server.p12 changeit
```
*Expected output:* `[TLS Server] Secure server listening on port 5443 (Protocols: TLSv1.3, TLSv1.2)`

### Step 3: Connect TLS Client
```bash
java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.TlsClientMain 127.0.0.1 5443 server.p12 changeit
```
*Expected output:* `[TLS Client] Connected securely to localhost:5443 [TLS TLSv1.3 | Cipher: TLS_AES_256_GCM_SHA384 | Server: CN=localhost,OU=ClassPulse]`

---

## 13. Troubleshooting Common Errors

### Error: `java.net.BindException: Address already in use`
- **Cause:** Another process is already bound to port `5000`, `5001`, `5002`, or `5443`.
- **Solution:** Identify and stop the conflicting process or specify an alternate port:
  ```bash
  # Check port 5000 on macOS/Linux:
  lsof -i :5000
  kill -9 <PID>

  # Or specify a different port when starting the server:
  java -cp server/target/server-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar com.classpulse.server.MainServer 5050
  ```

### Error: `java.net.ConnectException: Connection refused`
- **Cause:** The server is not running on the specified host/port, or the firewall is blocking connections.
- **Solution:** Verify the server is running (`ps aux | grep MainServer`) and that the client is connecting to `127.0.0.1 5000`.

### Error: `java.net.NoRouteToHostException: No route to host` (Multicast)
- **Cause:** On macOS hosts connected to certain Wi-Fi networks, the OS routing table rejects `224.0.0/4`.
- **Solution:** Pass the loopback interface explicitly (`lo0` on macOS, `lo` on Linux) or connect to a mobile hotspot:
  ```bash
  java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.MulticastAnnouncementReceiverMain 239.255.42.99 5002 lo0
  ```

### Error: `ClassNotFoundException: com.google.gson.Gson`
- **Cause:** Gson is not included on the classpath when running standalone main classes outside Maven.
- **Solution:** Ensure `$GSON` points to the local Maven repository path:
  ```bash
  GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"
  ```

### Error: `javax.net.ssl.SSLHandshakeException: PKIX path building failed`
- **Cause:** The TLS client does not trust the self-signed server certificate.
- **Solution:** Provide the server keystore as the client truststore argument:
  ```bash
  java -cp "client/target/client-1.0-SNAPSHOT.jar:common/target/common-1.0-SNAPSHOT.jar:$GSON" com.classpulse.client.network.TlsClientMain 127.0.0.1 5443 server.p12 changeit
  ```

### Campus Wi-Fi Client Isolation
- **Symptom:** Clients on separate laptops cannot connect to the server's IP address.
- **Solution:** Most campus and enterprise Wi-Fi networks block peer-to-peer device communication. For multi-laptop demonstrations, connect both laptops to a private phone hotspot or an ad-hoc local network.
