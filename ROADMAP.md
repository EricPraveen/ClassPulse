# Roadmap – ClassPulse

This roadmap is intentionally small and aligned with the five-member assignment split.

## Phase 0 – Foundation

- [x] Create Maven parent project and `common`, `server`, `client` modules.
- [x] Add shared starter models and protocol types.
- [x] Add project documentation and team responsibility boundaries.
- [ ] Confirm the official assignment requirements and team members.
- [ ] Agree on ports, message framing, and protocol payloads.

**Milestone:** every member can clone the repository and run `mvn clean install`.

## Phase 1 – Core client/server path

- [x] Implement the Java NIO central server.
- [x] Implement a basic client connection.
- [x] Implement classroom creation and joining.
- [x] Implement poll creation and answer submission.
- [x] Calculate and return poll results.

**Milestone:** lecturer and at least two student clients complete a poll workflow.

## Phase 2 – Required networking demonstrations

- [x] Add UDP heartbeat/status messages.
- [x] Add multicast announcements.
- [x] Add concurrent request processing and safe shared-state updates.
- [x] Add JSSE/TLS connection support.

**Milestone:** each assigned networking concept has a reproducible demonstration.

## Phase 3 – Integration and verification

- [x] Integrate all member branches.
- [x] Test multiple simultaneous clients.
- [x] Test invalid input and disconnect handling.
- [x] Verify UDP/multicast behaviour on the demonstration network.
- [x] Verify TLS handshake and secure client/server communication.
- [x] Update setup instructions and architecture documentation.

**Milestone:** a clean checkout builds and the agreed end-to-end demo works.

## Phase 4 – Submission

- [ ] Prepare final report based on implemented features.
- [ ] Capture evidence/screenshots or packet captures if required.
- [ ] Rehearse the group demonstration.
- [ ] Tag or identify the final submission commit.

**Milestone:** source code, report, and demo are ready for submission.
