package com.classpulse.client.gui;

import com.classpulse.client.network.ClientTransportException;
import com.classpulse.client.student.StudentClient;
import com.classpulse.common.protocol.Message;
import com.classpulse.common.protocol.MessageType;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

/**
 * Modern Java Swing Desktop GUI for the ClassPulse Student workflow.
 * Allows students to connect to the central server, join a classroom via code,
 * view active polls, and submit votes.
 */
public class StudentGuiApp extends JFrame {

    private final JTextField hostField = new JTextField("127.0.0.1", 10);
    private final JTextField portField = new JTextField("5050", 5);
    private final JButton connectBtn = new JButton("Connect");
    private final JLabel connectionStatusLabel = new JLabel("● Disconnected");

    // Join Classroom
    private final JTextField studentNameField = new JTextField("Alice", 12);
    private final JTextField roomCodeField = new JTextField(8);
    private final JButton joinRoomBtn = new JButton("Join Classroom");
    private final JLabel studentInfoLabel = new JLabel("Not enrolled");

    // Active Poll
    private final JButton fetchPollBtn = new JButton("Fetch Active Poll");
    private final JLabel questionLabel = new JLabel("No active poll loaded.");
    private final JPanel optionsPanel = new JPanel();
    private final ButtonGroup optionsGroup = new ButtonGroup();
    private final List<JRadioButton> radioButtons = new ArrayList<>();
    private final JButton submitVoteBtn = new JButton("Submit Answer");
    private final JLabel voteStatusLabel = new JLabel("Status: Awaiting vote");

    private StudentClient client;
    private String joinedRoomCode = null;
    private String studentId = null;
    private String activePollId = null;

    public StudentGuiApp() {
        this("127.0.0.1", 5050);
    }

    public StudentGuiApp(String defaultHost, int defaultPort) {
        super("ClassPulse - Student Polling App");
        this.hostField.setText(defaultHost);
        this.portField.setText(String.valueOf(defaultPort));

        initComponents();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(650, 580);
        setMinimumSize(new Dimension(550, 480));
        setLocationRelativeTo(null);
    }

    private void initComponents() {
        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBorder(new EmptyBorder(15, 15, 15, 15));

        // 1. Connection Panel
        JPanel connPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        connPanel.setBorder(new TitledBorder("1. Server Connection"));
        connPanel.add(new JLabel("Host:"));
        connPanel.add(hostField);
        connPanel.add(new JLabel("Port:"));
        connPanel.add(portField);
        connPanel.add(connectBtn);

        connectionStatusLabel.setForeground(Color.RED);
        connectionStatusLabel.setFont(connectionStatusLabel.getFont().deriveFont(Font.BOLD));
        connPanel.add(connectionStatusLabel);
        mainPanel.add(connPanel);

        // 2. Join Classroom Panel
        JPanel joinPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        joinPanel.setBorder(new TitledBorder("2. Join Classroom"));
        joinPanel.add(new JLabel("Display Name:"));
        joinPanel.add(studentNameField);
        joinPanel.add(new JLabel("Classroom Code:"));
        joinPanel.add(roomCodeField);
        joinPanel.add(joinRoomBtn);

        studentInfoLabel.setFont(studentInfoLabel.getFont().deriveFont(Font.BOLD));
        studentInfoLabel.setForeground(new Color(0, 102, 204));
        joinPanel.add(studentInfoLabel);
        mainPanel.add(joinPanel);

        // 3. Active Poll Panel
        JPanel pollPanel = new JPanel(new BorderLayout(10, 10));
        pollPanel.setBorder(new TitledBorder("3. Active Classroom Poll"));

        JPanel pollHeaderPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        pollHeaderPanel.add(fetchPollBtn);
        pollPanel.add(pollHeaderPanel, BorderLayout.NORTH);

        JPanel pollContentPanel = new JPanel();
        pollContentPanel.setLayout(new BoxLayout(pollContentPanel, BoxLayout.Y_AXIS));
        pollContentPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        pollContentPanel.setBackground(Color.WHITE);

        questionLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        questionLabel.setForeground(new Color(30, 30, 30));
        pollContentPanel.add(questionLabel);
        pollContentPanel.add(Box.createVerticalStrut(10));

        optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
        optionsPanel.setBackground(Color.WHITE);
        pollContentPanel.add(optionsPanel);

        JScrollPane pollScroll = new JScrollPane(pollContentPanel);
        pollScroll.setPreferredSize(new Dimension(500, 180));
        pollPanel.add(pollScroll, BorderLayout.CENTER);

        JPanel voteActionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        voteActionPanel.add(submitVoteBtn);
        voteStatusLabel.setFont(voteStatusLabel.getFont().deriveFont(Font.BOLD));
        voteActionPanel.add(voteStatusLabel);
        pollPanel.add(voteActionPanel, BorderLayout.SOUTH);

        mainPanel.add(pollPanel);

        add(new JScrollPane(mainPanel));

        // Listeners
        connectBtn.addActionListener(e -> toggleConnection());
        joinRoomBtn.addActionListener(e -> joinClassroom());
        fetchPollBtn.addActionListener(e -> fetchActivePoll());
        submitVoteBtn.addActionListener(e -> submitVote());

        updateUiState(false);
    }

    private void toggleConnection() {
        if (client != null && client.isConnected()) {
            client.disconnect();
            updateUiState(false);
            return;
        }

        String host = hostField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid port number", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        try {
            client = new StudentClient(host, port);
            client.connect();
            updateUiState(true);
            JOptionPane.showMessageDialog(this, "Connected to ClassPulse server!", "Success", JOptionPane.INFORMATION_MESSAGE);
        } catch (ClientTransportException ex) {
            JOptionPane.showMessageDialog(this, "Connection failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            updateUiState(false);
        }
    }

    private void joinClassroom() {
        String name = studentNameField.getText().trim();
        String code = roomCodeField.getText().trim().toUpperCase();

        if (name.isEmpty() || code.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter both display name and classroom code", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            Message resp = client.joinClassroom(code, name);
            if (resp != null && resp.getType() == MessageType.CLASSROOM_JOINED) {
                joinedRoomCode = resp.getPayloadString("classroomCode");
                studentId = resp.getPayloadString("studentId");
                studentInfoLabel.setText("Enrolled in: " + joinedRoomCode + " (" + studentId + ")");
                studentInfoLabel.setForeground(new Color(34, 139, 34));
                fetchPollBtn.setEnabled(true);
                JOptionPane.showMessageDialog(this, "Enrolled in Classroom: " + joinedRoomCode + "\nStudent ID: " + studentId, "Success", JOptionPane.INFORMATION_MESSAGE);
                fetchActivePoll();
            } else {
                String msg = (resp != null) ? resp.getPayloadString("message") : "Classroom does not exist";
                JOptionPane.showMessageDialog(this, "Join failed: " + msg, "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(), "Transport Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void fetchActivePoll() {
        if (joinedRoomCode == null || client == null || !client.isConnected()) {
            return;
        }

        try {
            Message resp = client.getActivePoll(joinedRoomCode, null);
            if (resp != null && resp.getType() == MessageType.POLL_CREATED) {
                activePollId = resp.getPayloadString("pollId");
                String q = resp.getPayloadString("question");
                List<String> options = resp.getPayloadList("options");

                questionLabel.setText("Q: " + q);
                optionsPanel.removeAll();
                optionsGroup.clearSelection();
                radioButtons.clear();

                if (options != null) {
                    for (int i = 0; i < options.size(); i++) {
                        JRadioButton rb = new JRadioButton(String.format("[%d] %s", i, options.get(i)));
                        rb.setBackground(Color.WHITE);
                        rb.setFont(new Font("SansSerif", Font.PLAIN, 13));
                        rb.setActionCommand(String.valueOf(i));
                        optionsGroup.add(rb);
                        radioButtons.add(rb);
                        optionsPanel.add(rb);
                        optionsPanel.add(Box.createVerticalStrut(5));
                    }
                }
                submitVoteBtn.setEnabled(true);
                voteStatusLabel.setText("Status: Poll loaded. Choose an option and vote.");
                voteStatusLabel.setForeground(Color.BLUE);
                optionsPanel.revalidate();
                optionsPanel.repaint();
            } else {
                String msg = (resp != null) ? resp.getPayloadString("message") : "No active poll";
                questionLabel.setText("No active poll currently found in room " + joinedRoomCode);
                optionsPanel.removeAll();
                optionsPanel.revalidate();
                optionsPanel.repaint();
                submitVoteBtn.setEnabled(false);
                voteStatusLabel.setText("Status: " + msg);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Failed to fetch poll: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void submitVote() {
        ButtonModel selected = optionsGroup.getSelection();
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "Please select an answer option first!", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int optionIdx = Integer.parseInt(selected.getActionCommand());

        try {
            Message resp = client.submitAnswer(joinedRoomCode, activePollId, studentId, optionIdx);
            if (resp != null && resp.getType() == MessageType.ANSWER_SUBMITTED) {
                voteStatusLabel.setText("Status: Vote recorded! [ACCEPTED]");
                voteStatusLabel.setForeground(new Color(34, 139, 34));
                submitVoteBtn.setEnabled(false); // Prevent UI re-submission
                for (JRadioButton rb : radioButtons) {
                    rb.setEnabled(false);
                }
                JOptionPane.showMessageDialog(this, "Vote Submitted Successfully!\nYour answer was recorded by the server.", "Success", JOptionPane.INFORMATION_MESSAGE);
            } else {
                String code = (resp != null) ? resp.getPayloadString("code") : "ERROR";
                String msg = (resp != null) ? resp.getPayloadString("message") : "Submission rejected";
                voteStatusLabel.setText("Status: " + code);
                voteStatusLabel.setForeground(Color.RED);
                JOptionPane.showMessageDialog(this, "Submission Error: " + msg + " [" + code + "]", "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error submitting answer: " + ex.getMessage(), "Transport Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateUiState(boolean connected) {
        if (connected) {
            connectBtn.setText("Disconnect");
            connectionStatusLabel.setText("● Connected");
            connectionStatusLabel.setForeground(new Color(34, 139, 34));
            joinRoomBtn.setEnabled(true);
        } else {
            connectBtn.setText("Connect");
            connectionStatusLabel.setText("● Disconnected");
            connectionStatusLabel.setForeground(Color.RED);
            joinRoomBtn.setEnabled(false);
            fetchPollBtn.setEnabled(false);
            submitVoteBtn.setEnabled(false);
            studentInfoLabel.setText("Not enrolled");
            studentInfoLabel.setForeground(Color.GRAY);
            questionLabel.setText("No active poll loaded.");
            optionsPanel.removeAll();
            optionsPanel.revalidate();
            optionsPanel.repaint();
            voteStatusLabel.setText("Status: Disconnected");
            voteStatusLabel.setForeground(Color.GRAY);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
            new StudentGuiApp().setVisible(true);
        });
    }
}
