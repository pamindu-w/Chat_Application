package com.networkchat.ui;

import com.networkchat.client.ClientConnection;
import com.networkchat.network.MessageProtocol;
import com.networkchat.network.NetworkConfig;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.IOException;

/** Swing login window. Connection work runs off the Event Dispatch Thread. */
public final class LoginFrame extends JFrame {
    private final JTextField hostField = new JTextField(NetworkConfig.DEFAULT_HOST);
    private final JTextField portField = new JTextField(String.valueOf(NetworkConfig.DEFAULT_PORT));
    private final JTextField usernameField = new JTextField();
    private final JButton connectButton = new JButton("Connect");

    public LoginFrame() {
        super("Network Chat - Login");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(360, 220);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel fields = new JPanel(new GridLayout(3, 2, 8, 8));
        fields.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 8, 16));
        fields.add(new JLabel("Server host:"));
        fields.add(hostField);
        fields.add(new JLabel("Server port:"));
        fields.add(portField);
        fields.add(new JLabel("Username:"));
        fields.add(usernameField);

        connectButton.addActionListener(event -> connect());
        usernameField.addActionListener(event -> connect());
        JPanel actions = new JPanel();
        actions.add(connectButton);

        add(fields, BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
    }

    private void connect() {
        String host = hostField.getText().trim();
        String username = usernameField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535) throw new NumberFormatException();
            MessageProtocol.login(username);
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this,
                    "Enter a valid port and username.", "Invalid login", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (host.isBlank()) {
            JOptionPane.showMessageDialog(this, "Server host cannot be empty.",
                    "Invalid login", JOptionPane.WARNING_MESSAGE);
            return;
        }

        connectButton.setEnabled(false);
        connectButton.setText("Connecting...");
        ChatFrame chatFrame = new ChatFrame();
        new SwingWorker<ClientConnection, Void>() {
            @Override
            protected ClientConnection doInBackground() throws IOException {
                ClientConnection connection = new ClientConnection(chatFrame::onMessage,
                        chatFrame::onDisconnected);
                try {
                    connection.connect(host, port, username);
                    return connection;
                } catch (IOException | RuntimeException e) {
                    connection.close();
                    throw e;
                }
            }

            @Override
            protected void done() {
                try {
                    chatFrame.attachConnection(get());
                    chatFrame.setVisible(true);
                    dispose();
                } catch (Exception e) {
                    connectButton.setEnabled(true);
                    connectButton.setText("Connect");
                    JOptionPane.showMessageDialog(LoginFrame.this,
                            "Could not connect: " + rootMessage(e),
                            "Connection failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private static String rootMessage(Exception exception) {
        Throwable cause = exception;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    public static void main(String[] args) {
        javax.swing.SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
