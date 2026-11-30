package com.classpulse.client.integration;

import com.classpulse.client.lecturer.LecturerClient;
import com.classpulse.client.student.StudentClient;
import com.classpulse.common.protocol.Message;
import com.classpulse.common.protocol.MessageType;
import com.classpulse.server.classroom.ClassroomManager;
import com.classpulse.server.classroom.ClassroomMessageHandler;
import com.classpulse.server.concurrency.WorkerPool;
import com.classpulse.server.nio.MessageHandler;
import com.classpulse.server.nio.NioServer;
import com.classpulse.server.poll.AnswerService;
import com.classpulse.server.poll.PollMessageHandler;
import com.classpulse.server.poll.PollService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Integrated Multi-Client Classroom Polling and Networking Tests")
class IntegratedMultiClientWorkflowTest {

    private NioServer server;
    private Thread serverThread;
    private WorkerPool workerPool;
    private int serverPort;

    @BeforeEach
    void setUp() throws Exception {
        ClassroomManager classroomManager = new ClassroomManager();
        ClassroomMessageHandler classroomHandler = new ClassroomMessageHandler(classroomManager);
        PollService pollService = new PollService(classroomManager);
        AnswerService answerService = new AnswerService(pollService);
        PollMessageHandler pollHandler = new PollMessageHandler(pollService, answerService);

        MessageHandler compositeHandler = (client, message) -> {
            Message response = classroomHandler.handleRequest(message);
            if (response == null) {
                response = pollHandler.handleRequest(message);
            }
            if (response != null && !client.isClosed()) {
                client.send(response);
            }
        };

        workerPool = new WorkerPool(8, 256, 3000);
        server = new NioServer(0, compositeHandler, workerPool);

        CountDownLatch startLatch = new CountDownLatch(1);
        serverThread = new Thread(() -> {
            try {
                server.start();
            } catch (Exception ignored) {
            }
        }, "integrated-test-nio-server");
        serverThread.setDaemon(true);
        serverThread.start();

        long deadline = System.currentTimeMillis() + 3000;
        while (!server.isRunning() || server.getPort() <= 0) {
            if (System.currentTimeMillis() > deadline) {
                fail("NioServer failed to start within timeout");
            }
            Thread.sleep(10);
        }
        serverPort = server.getPort();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) {
            server.stop();
        }
        if (serverThread != null) {
            serverThread.join(2000);
        }
        if (workerPool != null) {
            workerPool.shutdown();
        }
    }

    @Test
    @DisplayName("Complete end-to-end workflow: 1 Lecturer + 3 simultaneous Students with concurrent voting and result verification")
    void testCompleteIntegratedLecturerAndMultiStudentWorkflow() throws Exception {
        // --- 1. Lecturer connects and creates classroom ---
        try (LecturerClient lecturer = new LecturerClient("127.0.0.1", serverPort)) {
            lecturer.connect();
            assertTrue(lecturer.isConnected(), "Lecturer client should be connected to server");

            Message createClassResponse = lecturer.createClassroom("Prof. Andrew Tanenbaum");
            assertNotNull(createClassResponse, "Create classroom response must not be null");
            assertEquals(MessageType.CLASSROOM_CREATED, createClassResponse.getType());
            String classroomCode = createClassResponse.getPayloadString("classroomCode");
            String lecturerId = createClassResponse.getPayloadString("lecturerId");
            assertNotNull(classroomCode, "Classroom code must be assigned");
            assertEquals(6, classroomCode.length(), "Classroom code should be 6 characters");
            assertNotNull(lecturerId, "Lecturer ID must be assigned");

            // --- 2. Lecturer creates a multiple-choice poll ---
            List<String> options = List.of(
                    "UDP (User Datagram Protocol)",
                    "TCP (Transmission Control Protocol)",
                    "IP (Internet Protocol)",
                    "DNS (Domain Name System)"
            );
            Message createPollResponse = lecturer.createPoll(
                    classroomCode,
                    "Which transport protocol provides reliable byte stream delivery?",
                    options
            );
            assertNotNull(createPollResponse, "Create poll response must not be null");
            assertEquals(MessageType.POLL_CREATED, createPollResponse.getType());
            String pollId = createPollResponse.getPayloadString("pollId");
            assertNotNull(pollId, "Poll ID must be assigned");

            // --- 3. Connect 3 Student clients simultaneously ---
            try (StudentClient studentAlice = new StudentClient("127.0.0.1", serverPort);
                 StudentClient studentBob = new StudentClient("127.0.0.1", serverPort);
                 StudentClient studentCharlie = new StudentClient("127.0.0.1", serverPort)) {

                studentAlice.connect();
                studentBob.connect();
                studentCharlie.connect();
                assertTrue(studentAlice.isConnected());
                assertTrue(studentBob.isConnected());
                assertTrue(studentCharlie.isConnected());

                // --- 4. Verify joining invalid classroom returns error ---
                Message badJoinResponse = studentCharlie.joinClassroom("BADROOM", "Charlie");
                assertNotNull(badJoinResponse);
                assertEquals(MessageType.ERROR, badJoinResponse.getType(), "Joining nonexistent classroom should return ERROR");
                assertEquals("INVALID_CLASSROOM", badJoinResponse.getPayloadString("code"));

                // --- 5. All 3 students join the valid classroom ---
                Message joinAlice = studentAlice.joinClassroom(classroomCode, "Alice");
                assertEquals(MessageType.CLASSROOM_JOINED, joinAlice.getType());
                String aliceId = joinAlice.getPayloadString("studentId");
                assertNotNull(aliceId);

                Message joinBob = studentBob.joinClassroom(classroomCode, "Bob");
                assertEquals(MessageType.CLASSROOM_JOINED, joinBob.getType());
                String bobId = joinBob.getPayloadString("studentId");
                assertNotNull(bobId);

                Message joinCharlie = studentCharlie.joinClassroom(classroomCode, "Charlie");
                assertEquals(MessageType.CLASSROOM_JOINED, joinCharlie.getType());
                String charlieId = joinCharlie.getPayloadString("studentId");
                assertNotNull(charlieId);

                // --- 6. Students fetch active poll details ---
                Message pollForAlice = studentAlice.getActivePoll(classroomCode, null);
                assertEquals(MessageType.POLL_CREATED, pollForAlice.getType());
                assertEquals(pollId, pollForAlice.getPayloadString("pollId"));
                List<String> fetchedOptions = pollForAlice.getPayloadList("options");
                assertEquals(4, fetchedOptions.size());
                assertEquals("TCP (Transmission Control Protocol)", fetchedOptions.get(1));

                // --- 7. Concurrent Answer Submissions from multiple students ---
                int totalVoters = 3;
                CountDownLatch startGate = new CountDownLatch(1);
                CountDownLatch endGate = new CountDownLatch(totalVoters);
                ExecutorService voteExecutor = Executors.newFixedThreadPool(totalVoters);
                List<Message> submissionResponses = Collections.synchronizedList(new ArrayList<>());

                // Alice votes Option 1 ("TCP")
                voteExecutor.submit(() -> {
                    try {
                        startGate.await();
                        submissionResponses.add(studentAlice.submitAnswer(classroomCode, pollId, aliceId, 1));
                    } catch (Exception e) {
                        fail("Alice submission failed: " + e.getMessage());
                    } finally {
                        endGate.countDown();
                    }
                });

                // Bob votes Option 1 ("TCP")
                voteExecutor.submit(() -> {
                    try {
                        startGate.await();
                        submissionResponses.add(studentBob.submitAnswer(classroomCode, pollId, bobId, 1));
                    } catch (Exception e) {
                        fail("Bob submission failed: " + e.getMessage());
                    } finally {
                        endGate.countDown();
                    }
                });

                // Charlie votes Option 0 ("UDP")
                voteExecutor.submit(() -> {
                    try {
                        startGate.await();
                        submissionResponses.add(studentCharlie.submitAnswer(classroomCode, pollId, charlieId, 0));
                    } catch (Exception e) {
                        fail("Charlie submission failed: " + e.getMessage());
                    } finally {
                        endGate.countDown();
                    }
                });

                startGate.countDown(); // Launch all 3 submissions simultaneously
                assertTrue(endGate.await(5, TimeUnit.SECONDS), "All submissions should complete in time");
                voteExecutor.shutdown();

                assertEquals(3, submissionResponses.size());
                for (Message resp : submissionResponses) {
                    assertEquals(MessageType.ANSWER_SUBMITTED, resp.getType());
                    assertEquals("ACCEPTED", resp.getPayloadString("status"));
                }

                // --- 8. Prevent duplicate answer submission ---
                Message duplicateResponse = studentAlice.submitAnswer(classroomCode, pollId, aliceId, 2);
                assertNotNull(duplicateResponse);
                assertEquals(MessageType.ERROR, duplicateResponse.getType());
                assertEquals("DUPLICATE_ANSWER", duplicateResponse.getPayloadString("code"));

                // --- 9. Lecturer retrieves poll results and verifies accuracy ---
                Message resultsResponse = lecturer.getPollResults(pollId);
                assertNotNull(resultsResponse);
                assertEquals(MessageType.POLL_RESULTS, resultsResponse.getType());

                int totalResponses = resultsResponse.getPayloadInt("totalResponses");
                assertEquals(3, totalResponses, "Total responses must be exactly 3");

                Map<String, Object> payload = resultsResponse.getPayload();
                @SuppressWarnings("unchecked")
                Map<String, Object> counts = (Map<String, Object>) payload.get("optionResults");
                assertNotNull(counts, "Option results should be present");

                assertEquals(1, ((Number) counts.get("0")).intValue(), "Option 0 (UDP) should have 1 vote");
                assertEquals(2, ((Number) counts.get("1")).intValue(), "Option 1 (TCP) should have 2 votes");
                assertEquals(0, ((Number) counts.get("2")).intValue(), "Option 2 (IP) should have 0 votes");
                assertEquals(0, ((Number) counts.get("3")).intValue(), "Option 3 (DNS) should have 0 votes");

                @SuppressWarnings("unchecked")
                Map<String, Object> percentages = (Map<String, Object>) payload.get("optionPercentages");
                assertNotNull(percentages, "Option percentages should be present");
                assertEquals(33.3, ((Number) percentages.get("0")).doubleValue(), 0.1);
                assertEquals(66.7, ((Number) percentages.get("1")).doubleValue(), 0.1);

                // --- 10. Clean disconnects ---
                studentAlice.disconnect();
                studentBob.disconnect();
                studentCharlie.disconnect();
                assertFalse(studentAlice.isConnected());
                assertFalse(studentBob.isConnected());
                assertFalse(studentCharlie.isConnected());
            }

            lecturer.disconnect();
            assertFalse(lecturer.isConnected());
            assertTrue(server.isRunning(), "Server should still be running cleanly after client disconnects");
        }
    }

    @Test
    @DisplayName("Server resilience: handles abrupt client disconnections while continuing to serve active clients")
    void testServerResilienceWithConcurrentClientsAndAbruptDisconnections() throws Exception {
        int clientCount = 6;
        List<Socket> rawSockets = new ArrayList<>();
        try {
            for (int i = 0; i < clientCount; i++) {
                rawSockets.add(new Socket("127.0.0.1", serverPort));
            }

            // Abruptly close 3 of the sockets without graceful disconnect
            for (int i = 0; i < 3; i++) {
                rawSockets.get(i).close();
            }

            // The remaining active client and a new client should operate normally
            try (LecturerClient lecturer = new LecturerClient("127.0.0.1", serverPort);
                 StudentClient student = new StudentClient("127.0.0.1", serverPort)) {

                lecturer.connect();
                student.connect();

                Message roomMsg = lecturer.createClassroom("Prof. Grace Hopper");
                assertEquals(MessageType.CLASSROOM_CREATED, roomMsg.getType());
                String code = roomMsg.getPayloadString("classroomCode");

                Message joinMsg = student.joinClassroom(code, "Dave");
                assertEquals(MessageType.CLASSROOM_JOINED, joinMsg.getType());
            }
        } finally {
            for (Socket s : rawSockets) {
                try {
                    s.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    @Test
    @DisplayName("Multi-classroom isolation: simultaneous polls in distinct classrooms remain independent")
    void testMultipleConcurrentPollsAcrossDifferentClassrooms() throws Exception {
        try (LecturerClient lec1 = new LecturerClient("127.0.0.1", serverPort);
             LecturerClient lec2 = new LecturerClient("127.0.0.1", serverPort);
             StudentClient stu1 = new StudentClient("127.0.0.1", serverPort);
             StudentClient stu2 = new StudentClient("127.0.0.1", serverPort)) {

            lec1.connect();
            lec2.connect();
            stu1.connect();
            stu2.connect();

            // Room A
            Message roomA = lec1.createClassroom("Lecturer A");
            String codeA = roomA.getPayloadString("classroomCode");
            Message pollA = lec1.createPoll(codeA, "Class A Question", List.of("Yes", "No"));
            String pollIdA = pollA.getPayloadString("pollId");

            // Room B
            Message roomB = lec2.createClassroom("Lecturer B");
            String codeB = roomB.getPayloadString("classroomCode");
            Message pollB = lec2.createPoll(codeB, "Class B Question", List.of("True", "False"));
            String pollIdB = pollB.getPayloadString("pollId");

            assertNotEquals(codeA, codeB);
            assertNotEquals(pollIdA, pollIdB);

            // Stu1 joins Room A, Stu2 joins Room B
            Message joinA = stu1.joinClassroom(codeA, "Student in A");
            Message joinB = stu2.joinClassroom(codeB, "Student in B");
            String stuIdA = joinA.getPayloadString("studentId");
            String stuIdB = joinB.getPayloadString("studentId");

            // Vote
            Message voteA = stu1.submitAnswer(codeA, pollIdA, stuIdA, 0);
            Message voteB = stu2.submitAnswer(codeB, pollIdB, stuIdB, 1);
            assertEquals(MessageType.ANSWER_SUBMITTED, voteA.getType());
            assertEquals(MessageType.ANSWER_SUBMITTED, voteB.getType());

            // Results
            Message resA = lec1.getPollResults(pollIdA);
            Message resB = lec2.getPollResults(pollIdB);
            assertEquals(1, resA.getPayloadInt("totalResponses"));
            assertEquals(1, resB.getPayloadInt("totalResponses"));

            @SuppressWarnings("unchecked")
            Map<String, Object> countsA = (Map<String, Object>) resA.getPayload().get("optionResults");
            @SuppressWarnings("unchecked")
            Map<String, Object> countsB = (Map<String, Object>) resB.getPayload().get("optionResults");

            assertNotNull(countsA);
            assertNotNull(countsB);

            assertEquals(1, ((Number) countsA.get("0")).intValue());
            assertEquals(0, ((Number) countsA.get("1")).intValue());

            assertEquals(0, ((Number) countsB.get("0")).intValue());
            assertEquals(1, ((Number) countsB.get("1")).intValue());
        }
    }
}
