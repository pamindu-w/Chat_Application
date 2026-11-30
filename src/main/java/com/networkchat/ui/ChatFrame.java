package com.networkchat.ui;

import com.networkchat.client.ClientConnection;
import com.networkchat.model.ChatMessage;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Font;

/** Swing chat window. All visible updates are marshalled onto the Event Dispatch Thread. */
public final class ChatFrame extends JFrame {
    private final JTextArea history = new JTextArea();
    private final JTextField messageField = new JTextField();
    private final JButton sendButton = new JButton("Send");
    private final JLabel status = new JLabel("Connected");
    private ClientConnection connection;

    public ChatFrame() {
        super("Network Chat");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(620, 430);
        setLocationRelativeTo(null);

        history.setEditable(false);
        history.setLineWrap(true);
        history.setWrapStyleWord(true);
        history.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        history.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanelWrapper inputPanel = new JPanelWrapper(new BorderLayout(8, 8));
        inputPanel.add(messageField, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);
        inputPanel.add(status, BorderLayout.WEST);

        sendButton.addActionListener(event -> sendMessage());
        messageField.addActionListener(event -> sendMessage());
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent event) {
                disconnect();
            }
        });

        add(new JScrollPane(history), BorderLayout.CENTER);
        add(inputPanel, BorderLayout.SOUTH);
    }

    public void attachConnection(ClientConnection connection) {
        this.connection = connection;
        status.setText("Connected as " + connection.getUsername());
        messageField.requestFocusInWindow();
    }

    public void onMessage(ChatMessage message) {
        SwingUtilities.invokeLater(() -> {
            String text = switch (message.type()) {
                case JOIN -> "* " + message.username() + " joined the chat";
                case LEAVE -> "* " + message.username() + " left the chat";
                case CHAT -> message.username() + ": " + message.body();
                case ERROR -> "[ERROR] " + message.body();
            };
            history.append(text + System.lineSeparator());
            history.setCaretPosition(history.getDocument().getLength());
        });
    }

    public void onDisconnected(String reason) {
        SwingUtilities.invokeLater(() -> {
            status.setText("Disconnected");
            sendButton.setEnabled(false);
            messageField.setEnabled(false);
            history.append("[DISCONNECTED] " + reason + System.lineSeparator());
        });
    }

    private void sendMessage() {
        if (connection == null) return;
        String text = messageField.getText();
        if (text.isBlank()) return;
        try {
            connection.sendChatMessage(text);
            messageField.setText("");
        } catch (RuntimeException exception) {
            onDisconnected(exception.getMessage());
        }
    }

    private void disconnect() {
        if (connection != null) connection.disconnect();
        dispose();
        System.exit(0);
    }

    /** Small BorderLayout-backed panel used to keep the input controls readable. */
    private static final class JPanelWrapper extends javax.swing.JPanel {
        private JPanelWrapper(java.awt.LayoutManager layout) {
            super(layout);
            setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        }
    }
}
