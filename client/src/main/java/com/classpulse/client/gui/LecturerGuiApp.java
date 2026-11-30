package com.classpulse.client.gui;

import com.classpulse.client.lecturer.LecturerClient;
import com.classpulse.client.network.ClientTransportException;
import com.classpulse.common.protocol.Message;
import com.classpulse.common.protocol.MessageType;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Modern Java Swing Desktop GUI for the ClassPulse Lecturer workflow.
 * Allows lecturers to create classrooms, author polls, and observe live graphical poll results.
 */
public class LecturerGuiApp extends JFrame {

    private final JTextField hostField = new JTextField("127.0.0.1", 10);
    private final JTextField portField = new JTextField("5050", 5);
    private final JButton connectBtn = new JButton("Connect");
    private final JLabel connectionStatusLabel = new JLabel("● Disconnected");

    // Classroom
    private final JTextField lecturerNameField = new JTextField("Prof Eric", 12);
    private final JButton createRoomBtn = new JButton("Create Classroom");
    private final JLabel roomCodeDisplay = new JLabel("None");

    // Poll
    private final JTextField questionField = new JTextField("Which transport protocol guarantees in-order delivery?", 25);
    private final DefaultListModel<String> optionsListModel = new DefaultListModel<>();
    private final JList<String> optionsList = new JList<>(optionsListModel);
    private final JTextField newOptionField = new JTextField(12);
    private final JButton addOptionBtn = new JButton("Add Option");
    private final JButton removeOptionBtn = new JButton("Remove Selected");
    private final JButton publishPollBtn = new JButton("Publish Poll");
    private final JLabel pollIdDisplay = new JLabel("None");

    // Results
    private final JButton refreshResultsBtn = new JButton("Refresh Results");
    private final JCheckBox autoRefreshCheck = new JCheckBox("Auto-refresh (2s)");
    private final JLabel totalVotesLabel = new JLabel("Total Responses: 0");
    private final JPanel resultsBarsPanel = new JPanel();
    private final Timer autoRefreshTimer;

    private LecturerClient client;
    private String activeRoomCode = null;
    private String activePollId = null;

    public LecturerGuiApp() {
        this("127.0.0.1", 5050);
    }

    public LecturerGuiApp(String defaultHost, int defaultPort) {
        super("ClassPulse - Lecturer Control Panel");
        this.hostField.setText(defaultHost);
        this.portField.setText(String.valueOf(defaultPort));

        // Default poll options
        optionsListModel.addElement("TCP (Transmission Control Protocol)");
        optionsListModel.addElement("UDP (User Datagram Protocol)");

        initComponents();

        autoRefreshTimer = new Timer(2000, e -> {
            if (client != null && client.isConnected() && activePollId != null) {
                fetchAndDisplayResults();
            }
        });

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 750);
        setMinimumSize(new Dimension(650, 600));
        setLocationRelativeTo(null);
    }

    private void initComponents() {
        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBorder(new EmptyBorder(15, 15, 15, 15));

        // 1. Connection Header Panel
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

        // 2. Classroom Panel
        JPanel roomPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 5));
        roomPanel.setBorder(new TitledBorder("2. Classroom Management"));
        roomPanel.add(new JLabel("Lecturer Name:"));
        roomPanel.add(lecturerNameField);
        roomPanel.add(createRoomBtn);

        JLabel codeLabelTitle = new JLabel("Room Code: ");
        codeLabelTitle.setFont(codeLabelTitle.getFont().deriveFont(Font.BOLD, 14f));
        roomPanel.add(codeLabelTitle);

        roomCodeDisplay.setFont(roomCodeDisplay.getFont().deriveFont(Font.BOLD, 18f));
        roomCodeDisplay.setForeground(new Color(0, 102, 204));
        roomPanel.add(roomCodeDisplay);
        mainPanel.add(roomPanel);

        // 3. Poll Creation Panel
        JPanel pollPanel = new JPanel(new BorderLayout(10, 10));
        pollPanel.setBorder(new TitledBorder("3. Author Poll"));

        JPanel qPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        qPanel.add(new JLabel("Question:"));
        qPanel.add(questionField);
        pollPanel.add(qPanel, BorderLayout.NORTH);

        JPanel optCenterPanel = new JPanel(new BorderLayout(5, 5));
        optionsList.setVisibleRowCount(4);
        JScrollPane optScroll = new JScrollPane(optionsList);
        optScroll.setPreferredSize(new Dimension(300, 80));
        optCenterPanel.add(optScroll, BorderLayout.CENTER);

        JPanel addOptPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addOptPanel.add(new JLabel("New Option:"));
        addOptPanel.add(newOptionField);
        addOptPanel.add(addOptionBtn);
        addOptPanel.add(removeOptionBtn);
        optCenterPanel.add(addOptPanel, BorderLayout.SOUTH);
        pollPanel.add(optCenterPanel, BorderLayout.CENTER);

        JPanel publishPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        publishPanel.add(publishPollBtn);
        publishPanel.add(new JLabel("Active Poll ID:"));
        pollIdDisplay.setFont(pollIdDisplay.getFont().deriveFont(Font.BOLD));
        pollIdDisplay.setForeground(new Color(34, 139, 34));
        publishPanel.add(pollIdDisplay);
        pollPanel.add(publishPanel, BorderLayout.SOUTH);
        mainPanel.add(pollPanel);

        // 4. Results Panel
        JPanel resultsOuterPanel = new JPanel(new BorderLayout(10, 10));
        resultsOuterPanel.setBorder(new TitledBorder("4. Live Poll Results"));

        JPanel resControlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        resControlPanel.add(refreshResultsBtn);
        resControlPanel.add(autoRefreshCheck);
        totalVotesLabel.setFont(totalVotesLabel.getFont().deriveFont(Font.BOLD, 13f));
        resControlPanel.add(totalVotesLabel);
        resultsOuterPanel.add(resControlPanel, BorderLayout.NORTH);

        resultsBarsPanel.setLayout(new BoxLayout(resultsBarsPanel, BoxLayout.Y_AXIS));
        resultsBarsPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        resultsBarsPanel.setBackground(Color.WHITE);
        JScrollPane resultsScroll = new JScrollPane(resultsBarsPanel);
        resultsScroll.setPreferredSize(new Dimension(600, 200));
        resultsOuterPanel.add(resultsScroll, BorderLayout.CENTER);

        mainPanel.add(resultsOuterPanel);

        add(new JScrollPane(mainPanel));

        // Listeners
        connectBtn.addActionListener(e -> toggleConnection());
        createRoomBtn.addActionListener(e -> createClassroom());
        addOptionBtn.addActionListener(e -> addOption());
        removeOptionBtn.addActionListener(e -> removeSelectedOption());
        publishPollBtn.addActionListener(e -> publishPoll());
        refreshResultsBtn.addActionListener(e -> fetchAndDisplayResults());
        autoRefreshCheck.addActionListener(e -> {
            if (autoRefreshCheck.isSelected()) {
                autoRefreshTimer.start();
            } else {
                autoRefreshTimer.stop();
            }
        });

        updateUiState(false);
    }

    private void toggleConnection() {
        if (client != null && client.isConnected()) {
            client.disconnect();
            autoRefreshTimer.stop();
            autoRefreshCheck.setSelected(false);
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
            client = new LecturerClient(host, port);
            client.connect();
            updateUiState(true);
            JOptionPane.showMessageDialog(this, "Connected to ClassPulse server at " + host + ":" + port, "Success", JOptionPane.INFORMATION_MESSAGE);
        } catch (ClientTransportException ex) {
            JOptionPane.showMessageDialog(this, "Failed to connect: " + ex.getMessage(), "Connection Error", JOptionPane.ERROR_MESSAGE);
            updateUiState(false);
        }
    }

    private void createClassroom() {
        String name = lecturerNameField.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter lecturer name", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            Message resp = client.createClassroom(name);
            if (resp != null && resp.getType() == MessageType.CLASSROOM_CREATED) {
                activeRoomCode = resp.getPayloadString("classroomCode");
                roomCodeDisplay.setText(activeRoomCode);
                JOptionPane.showMessageDialog(this, "Classroom Created!\nJoin Code: " + activeRoomCode, "Success", JOptionPane.INFORMATION_MESSAGE);
            } else {
                String msg = (resp != null) ? resp.getPayloadString("message") : "Unknown error";
                JOptionPane.showMessageDialog(this, "Classroom creation failed: " + msg, "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(), "Transport Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void addOption() {
        String opt = newOptionField.getText().trim();
        if (!opt.isEmpty()) {
            optionsListModel.addElement(opt);
            newOptionField.setText("");
        }
    }

    private void removeSelectedOption() {
        int idx = optionsList.getSelectedIndex();
        if (idx != -1 && optionsListModel.size() > 2) {
            optionsListModel.remove(idx);
        } else if (optionsListModel.size() <= 2) {
            JOptionPane.showMessageDialog(this, "A poll must have at least 2 options", "Warning", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void publishPoll() {
        if (activeRoomCode == null) {
            JOptionPane.showMessageDialog(this, "Please create a classroom first!", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String q = questionField.getText().trim();
        if (q.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Question cannot be blank", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (optionsListModel.size() < 2) {
            JOptionPane.showMessageDialog(this, "Please provide at least 2 options", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        List<String> options = new ArrayList<>();
        for (int i = 0; i < optionsListModel.size(); i++) {
            options.add(optionsListModel.get(i));
        }

        try {
            Message resp = client.createPoll(activeRoomCode, q, options);
            if (resp != null && resp.getType() == MessageType.POLL_CREATED) {
                activePollId = resp.getPayloadString("pollId");
                pollIdDisplay.setText(activePollId);
                JOptionPane.showMessageDialog(this, "Poll Published Successfully!\nPoll ID: " + activePollId, "Success", JOptionPane.INFORMATION_MESSAGE);
                fetchAndDisplayResults();
            } else {
                String msg = (resp != null) ? resp.getPayloadString("message") : "Failed";
                JOptionPane.showMessageDialog(this, "Poll creation failed: " + msg, "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(), "Transport Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void fetchAndDisplayResults() {
        if (activePollId == null || client == null || !client.isConnected()) {
            return;
        }
        try {
            Message resp = client.getPollResults(activePollId);
            if (resp != null && resp.getType() == MessageType.POLL_RESULTS) {
                renderResults(resp);
            }
        } catch (Exception ignored) {
        }
    }

    @SuppressWarnings("unchecked")
    private void renderResults(Message response) {
        resultsBarsPanel.removeAll();

        int total = response.getPayloadInt("totalResponses");
        totalVotesLabel.setText("Total Responses: " + total);

        List<String> options = response.getPayloadList("options");
        Map<String, Object> counts = (Map<String, Object>) response.getPayload().get("optionResults");
        Map<String, Object> pcts = (Map<String, Object>) response.getPayload().get("optionPercentages");

        if (options != null) {
            for (int i = 0; i < options.size(); i++) {
                String optName = options.get(i);
                int count = (counts != null && counts.get(String.valueOf(i)) != null)
                        ? ((Number) counts.get(String.valueOf(i))).intValue() : 0;
                double pct = (pcts != null && pcts.get(String.valueOf(i)) != null)
                        ? ((Number) pcts.get(String.valueOf(i))).doubleValue() : 0.0;

                JPanel barRow = new JPanel(new BorderLayout(10, 5));
                barRow.setMaximumSize(new Dimension(Short.MAX_VALUE, 40));
                barRow.setBackground(Color.WHITE);

                JLabel label = new JLabel(String.format("[%d] %s", i, optName));
                label.setPreferredSize(new Dimension(280, 25));
                label.setFont(new Font("SansSerif", Font.BOLD, 12));

                JProgressBar bar = new JProgressBar(0, 100);
                bar.setValue((int) Math.round(pct));
                bar.setStringPainted(true);
                bar.setString(String.format("%d votes (%.1f%%)", count, pct));
                bar.setForeground(new Color(51, 153, 255));
                bar.setFont(new Font("SansSerif", Font.BOLD, 11));

                barRow.add(label, BorderLayout.WEST);
                barRow.add(bar, BorderLayout.CENTER);
                resultsBarsPanel.add(barRow);
                resultsBarsPanel.add(Box.createVerticalStrut(8));
            }
        }

        resultsBarsPanel.revalidate();
        resultsBarsPanel.repaint();
    }

    private void updateUiState(boolean connected) {
        if (connected) {
            connectBtn.setText("Disconnect");
            connectionStatusLabel.setText("● Connected");
            connectionStatusLabel.setForeground(new Color(34, 139, 34));
            createRoomBtn.setEnabled(true);
            publishPollBtn.setEnabled(true);
            refreshResultsBtn.setEnabled(true);
        } else {
            connectBtn.setText("Connect");
            connectionStatusLabel.setText("● Disconnected");
            connectionStatusLabel.setForeground(Color.RED);
            createRoomBtn.setEnabled(false);
            publishPollBtn.setEnabled(false);
            refreshResultsBtn.setEnabled(false);
            roomCodeDisplay.setText("None");
            pollIdDisplay.setText("None");
            resultsBarsPanel.removeAll();
            resultsBarsPanel.revalidate();
            resultsBarsPanel.repaint();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
            new LecturerGuiApp().setVisible(true);
        });
    }
}
