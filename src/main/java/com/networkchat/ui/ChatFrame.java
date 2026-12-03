package com.networkchat.ui;

import com.networkchat.client.ClientConnection;
import com.networkchat.model.ChatMessage;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;

/** Polished dark chat window. Network callbacks are always rendered on Swing's EDT. */
public final class ChatFrame extends JFrame {
    private final JTextArea history = new JTextArea();
    private final JTextField messageField = new JTextField();
    private final JButton sendButton = new JButton("Send >");
    private final JLabel status = new JLabel("Connecting");
    private ClientConnection connection;

    public ChatFrame() {
        super("Network Chat");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(620, 430));
        setSize(760, 520);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BACKGROUND);
        setContentPane(root);
        root.add(createHeader(), BorderLayout.NORTH);
        root.add(createHistory(), BorderLayout.CENTER);
        root.add(createComposer(), BorderLayout.SOUTH);

        sendButton.addActionListener(event -> sendMessage());
        messageField.addActionListener(event -> sendMessage());
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent event) {
                disconnect();
            }
        });
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(UiTheme.SURFACE);
        header.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        JPanel titles = new JPanel(new GridBagLayout());
        titles.setOpaque(false);
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.anchor = GridBagConstraints.WEST;
        JLabel title = new JLabel("Network Chat");
        title.setForeground(UiTheme.TEXT);
        title.setFont(UiTheme.font(Font.BOLD, 21));
        titles.add(title, constraints);
        constraints.gridy = 1;
        JLabel subtitle = new JLabel("Messages are delivered through your chat server");
        subtitle.setForeground(UiTheme.MUTED);
        subtitle.setFont(UiTheme.font(Font.PLAIN, 12));
        titles.add(subtitle, constraints);
        status.setForeground(UiTheme.SUCCESS);
        status.setFont(UiTheme.font(Font.BOLD, 12));
        header.add(titles, BorderLayout.WEST);
        header.add(status, BorderLayout.EAST);
        return header;
    }

    private JScrollPane createHistory() {
        history.setEditable(false);
        history.setLineWrap(true);
        history.setWrapStyleWord(true);
        history.setFont(UiTheme.font(Font.PLAIN, 14));
        history.setForeground(UiTheme.TEXT);
        history.setBackground(UiTheme.BACKGROUND);
        history.setCaretColor(UiTheme.TEXT);
        history.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        JScrollPane scrollPane = new JScrollPane(history);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getViewport().setBackground(UiTheme.BACKGROUND);
        scrollPane.getVerticalScrollBar().setUnitIncrement(14);
        return scrollPane;
    }

    private JPanel createComposer() {
        JPanel composer = new JPanel(new BorderLayout(12, 8));
        composer.setBackground(UiTheme.SURFACE);
        composer.setBorder(BorderFactory.createEmptyBorder(14, 20, 16, 20));
        UiTheme.styleField(messageField);
        UiTheme.styleButton(sendButton);
        composer.add(messageField, BorderLayout.CENTER);
        composer.add(sendButton, BorderLayout.EAST);
        JLabel hint = new JLabel("Press Enter to send  •  /quit to disconnect");
        hint.setForeground(UiTheme.MUTED);
        hint.setFont(UiTheme.font(Font.PLAIN, 11));
        JPanel wrapper = new JPanel(new BorderLayout(0, 6));
        wrapper.setOpaque(false);
        wrapper.add(composer, BorderLayout.CENTER);
        wrapper.add(hint, BorderLayout.SOUTH);
        return wrapper;
    }

    public void attachConnection(ClientConnection connection) {
        this.connection = connection;
        status.setText(connection.getUsername() + " online");
        status.setForeground(UiTheme.SUCCESS);
        messageField.requestFocusInWindow();
    }

    public void onMessage(ChatMessage message) {
        SwingUtilities.invokeLater(() -> {
            String text = switch (message.type()) {
                case JOIN -> "-- " + message.username() + " joined the chat";
                case LEAVE -> "-- " + message.username() + " left the chat";
                case CHAT -> message.username() + ":  " + message.body();
                case ERROR -> "[ERROR]  " + message.body();
            };
            appendHistory(text);
        });
    }

    private void appendHistory(String line) {
        history.append(line + System.lineSeparator());
        history.setCaretPosition(history.getDocument().getLength());
    }

    public void onDisconnected(String reason) {
        SwingUtilities.invokeLater(() -> {
            status.setText("Disconnected");
            status.setForeground(UiTheme.DANGER);
            sendButton.setEnabled(false);
            messageField.setEnabled(false);
            history.append("[DISCONNECTED]  " + reason + System.lineSeparator());
        });
    }

private void sendMessage() {
    if (connection == null || !connection.isConnected()) {
        return;
    }

    String text = messageField.getText();

    if (text.isBlank()) {
        return;
    }

    try {
        connection.sendChatMessage(text);

        // Display the sender's own message in the chat history.
        appendHistory(connection.getUsername() + ":  " + text);

        messageField.setText("");

    } catch (IllegalArgumentException exception) {
        // Invalid user input is not a network disconnection.
        appendHistory("[ERROR] " + exception.getMessage());

    } catch (RuntimeException exception) {
        if (!connection.isConnected()) {
            onDisconnected(exception.getMessage());
        } else {
            appendHistory("[ERROR] " + exception.getMessage());
        }
    }
}



    private void disconnect() {
        if (connection != null) connection.disconnect();
        dispose();
        System.exit(0);
    }
}
