# Final Submission Checklist – ClassPulse

**Course:** IN3111 – Network Programming  
**Project:** ClassPulse Real-Time Classroom Polling System  
**Repository:** https://github.com/EricPraveen/ClassPulse  
**Submission Target:** University Academic Evaluation  

This checklist tracks the readiness of the ClassPulse codebase, documentation, test verification, and submission assets. Items are marked `[x]` only when concrete implementation and verification evidence exists; pending handover items are marked `[ ]`.

---

## 1. Project and Build

- [x] **All source files are committed:** The repository working tree is clean with zero uncommitted source files.
- [x] **All Maven modules build successfully:** Clean compilation and packaging across `common`, `server`, and `client` modules (`mvn clean package` yields `BUILD SUCCESS`).
- [x] **Java 21 requirement is documented:** JDK 21 (LTS) prerequisite is explicitly stated in `pom.xml`, `README.md`, and `docs/setup-guide.md`.
- [x] **No unnecessary generated files are committed:** `.gitignore` excludes `target/`, IDE files (`.idea/`, `.vscode/`, `.classpath`, `.project`), OS metadata (`.DS_Store`), and temporary dumps.
- [x] **Repository contains the final working implementation:** Full functional implementations of all 5 team members' responsibilities are integrated into the repository.

---

## 2. Functionality

- [x] **Server starts successfully:** Java NIO central server starts on TCP port `5000` (or user-defined port), binding `ServerSocketChannel` and initializing the selector loop.
- [x] **Lecturer can create a classroom:** Lecturer client creates classrooms via `CREATE_CLASSROOM` request, receiving a generated 6-character room code and `lecturerId`.
- [x] **Students can join a classroom:** Student clients join active rooms using the room code via `JOIN_CLASSROOM`, receiving `CLASSROOM_JOINED` and a unique `studentId`. Nonexistent codes are safely rejected with `INVALID_CLASSROOM`.
- [x] **Lecturer can create polls:** Lecturer authors multiple-choice questions with 2+ options via `CREATE_POLL`, receiving a unique `pollId`.
- [x] **Students can submit answers:** Connected students retrieve active polls (`GET_POLL`) and submit option choices (`SUBMIT_ANSWER`), receiving `ANSWER_SUBMITTED` (`ACCEPTED`). Duplicate submissions are rejected with `DUPLICATE_ANSWER`.
- [x] **Results are calculated and displayed correctly:** Server computes total vote count, individual option tallies, and percentage breakdowns without loss of precision (`POLL_RESULTS`).
- [x] **Multiple clients can participate:** Verified simultaneously with 1 central server, 1 lecturer client, and 3+ concurrent student clients in `IntegratedMultiClientWorkflowTest`.
- [x] **Implemented networking features have been tested:** End-to-end integration tests verify complete workflows, error handling, and socket disconnections.

---

## 3. Networking Concepts

- [x] **Java NIO demonstrated:** Non-blocking `ServerSocketChannel` and `SocketChannel` multiplexed by a single-threaded `Selector` event loop (`NioServer`).
- [x] **TCP communication demonstrated:** Length-prefixed framing over stream sockets (`TcpClient`, `ProtocolFramer`) with timeout and auto-reconnect handling.
- [x] **UDP functionality demonstrated:** Independent UDP heartbeat presence monitoring on port `5001` (`UdpHeartbeatServer`, `UdpHeartbeatClient`, `ClientStatusTracker`).
- [x] **Multicast demonstrated:** One-to-many classroom announcements over administratively scoped group `239.255.42.99:5002` with TTL `1` (`MulticastAnnouncementSender`, `MulticastAnnouncementReceiver`).
- [x] **Multithreading/concurrency demonstrated:** Request offloading via `WorkerPool` bounded thread executor and thread-safe poll state synchronization (`PollResponseState`, `ReentrantReadWriteLock`, atomic counters).
- [x] **JSSE / TLS demonstrated:** Authenticated and encrypted client-server channel on TCP port `5443` supporting TLSv1.3 and TLSv1.2 with PKCS12 keystores (`TlsServer`, `TlsClient`).

---

## 4. Documentation and Report

- [x] **README is complete:** `README.md` provides project overview, module structure, prerequisites, clone and build instructions, component run commands, and known limitations.
- [x] **Setup instructions are verified:** `docs/setup-guide.md` details installation, step-by-step multi-client demonstration instructions, port allocations, and troubleshooting.
- [x] **Architecture documentation matches the code:** `docs/architecture.md` includes Mermaid sequence diagrams, module topology, and concurrency boundaries matching source code.
- [x] **Communication protocol is documented:** `docs/communication-protocol.md` details length-prefixed framing, `Message` JSON envelopes, request/response types, and error codes.
- [x] **Report includes accurate implementation details:** `docs/assignment-report-evidence.md` describes implemented features, responsible classes, and technical details.
- [x] **Testing results are recorded:** Automated test outcomes (158 passing tests) are documented with test names, expected results, and actual statuses.
- [ ] **Evidence screenshots or terminal outputs are collected:** *(Pending manual capture by team members during final demonstration rehearsal).*
- [x] **Team member contributions are documented:** `docs/team-responsibilities.md` records the five allocated member areas (NIO, TCP, UDP/Multicast, Concurrency, TLS).

---

## 5. GitHub and Final Handover

- [x] **All required issues are closed or have an explained status:** GitHub issues #5, #6, #7, #8, #9, #10, #11, #13, #14, #15, and #16 have been implemented, verified, and merged. Issue #17 tracks this final documentation milestone.
- [ ] **Changes are merged into `main` after review:** *(PR targeting `main` is submitted and pending group review).*
- [x] **No temporary debugging code remains:** Codebase is free of ad-hoc print statements or hard-coded file paths.
- [x] **No credentials, private keys, or sensitive files are committed:** No production secrets or certificates are committed; development keystores use standard test passwords (`changeit`).
- [x] **Final repository URL is ready for submission:** `https://github.com/EricPraveen/ClassPulse` is configured and accessible.
