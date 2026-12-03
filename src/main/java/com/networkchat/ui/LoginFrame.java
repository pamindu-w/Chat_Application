package com.networkchat.ui;

import com.networkchat.client.ClientConnection;
import com.networkchat.network.NetworkConfig;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;

/** Login window for the desktop chat client. */
public final class LoginFrame extends JFrame {
    private final JTextField hostField = new JTextField(NetworkConfig.DEFAULT_HOST);
    private final JTextField portField = new JTextField(String.valueOf(NetworkConfig.DEFAULT_PORT));
    private final JTextField usernameField = new JTextField();
    private final JLabel feedbackLabel = new JLabel(" ");
    private final JButton connectButton = new JButton("Connect");

    public LoginFrame() {
        super("Network Chat");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(480, 560);
        setMinimumSize(new Dimension(440, 520));
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(0, 22));
        root.setBackground(UiTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(34, 42, 34, 42));

        JPanel branding = new JPanel(new GridBagLayout());
        branding.setOpaque(false);
        GridBagConstraints brandConstraints = new GridBagConstraints();
        brandConstraints.gridx = 0;
        brandConstraints.gridy = 0;
        brandConstraints.anchor = GridBagConstraints.WEST;
        brandConstraints.gridy = 0;
        brandConstraints.insets = new Insets(0, 0, 0, 0);
        JLabel title = new JLabel("Welcome to Network Chat");
        title.setFont(UiTheme.font(Font.BOLD, 27));
        title.setForeground(UiTheme.TEXT);
        branding.add(title, brandConstraints);

        brandConstraints.gridy++;
        brandConstraints.insets = new Insets(7, 0, 0, 0);
        JLabel subtitle = new JLabel("Connect with your team in real time.");
        subtitle.setFont(UiTheme.font(Font.PLAIN, 14));
        subtitle.setForeground(UiTheme.MUTED);
        branding.add(subtitle, brandConstraints);
        root.add(branding, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.anchor = GridBagConstraints.WEST;

        addField(form, constraints, "SERVER HOST", hostField);
        addField(form, constraints, "SERVER PORT", portField);
        addField(form, constraints, "YOUR USERNAME", usernameField);

        constraints.gridy++;
        constraints.insets = new Insets(24, 0, 0, 0);
        connectButton.setPreferredSize(new Dimension(0, 46));
        UiTheme.styleButton(connectButton);
        form.add(connectButton, constraints);

        constraints.gridy++;
        constraints.insets = new Insets(13, 0, 0, 0);
        feedbackLabel.setFont(UiTheme.font(Font.PLAIN, 12));
        feedbackLabel.setForeground(UiTheme.MUTED);
        form.add(feedbackLabel, constraints);
        root.add(form, BorderLayout.CENTER);

        JLabel footer = new JLabel("IN3111  •  SocketChannel client");
        footer.setFont(UiTheme.font(Font.PLAIN, 11));
        footer.setForeground(UiTheme.MUTED);
        root.add(footer, BorderLayout.SOUTH);

        connectButton.addActionListener(event -> connect());
        getRootPane().setDefaultButton(connectButton);
        setContentPane(root);
    }

    private void addField(JPanel form, GridBagConstraints constraints, String labelText,
                          JTextField field) {
        JLabel label = new JLabel(labelText);
        label.setFont(UiTheme.font(Font.BOLD, 11));
        label.setForeground(UiTheme.MUTED);
        constraints.insets = new Insets(0, 0, 7, 0);
        form.add(label, constraints);

        constraints.gridy++;
        constraints.insets = new Insets(0, 0, 18, 0);
        field.setPreferredSize(new Dimension(0, 42));
        UiTheme.styleField(field);
        form.add(field, constraints);
        constraints.gridy++;
    }
private void connect() {
    String host = hostField.getText().trim();
    String username = usernameField.getText().trim();
    String portText = portField.getText().trim();

    // Validate host
    if (host.isEmpty()) {
        showFeedback("Please enter the server host.", true);
        hostField.requestFocusInWindow();
        return;
    }

    // Validate username
    if (username.isEmpty()) {
        showFeedback("Username cannot be empty.", true);
        usernameField.requestFocusInWindow();
        return;
    }

    if (username.length() > NetworkConfig.MAX_USERNAME_LENGTH) {
        showFeedback(
                "Username cannot exceed "
                        + NetworkConfig.MAX_USERNAME_LENGTH + " characters.",
                true
        );
        usernameField.requestFocusInWindow();
        return;
    }

    if (username.contains("|") || username.contains("\n")
            || username.contains("\r")) {
        showFeedback("Username contains invalid characters.", true);
        usernameField.requestFocusInWindow();
        return;
    }

    // Validate port
    int port;
    try {
        port = Integer.parseInt(portText);
    } catch (NumberFormatException exception) {
        showFeedback("Please enter a valid port number.", true);
        portField.requestFocusInWindow();
        return;
    }

    if (port < 1 || port > 65535) {
        showFeedback("Port must be between 1 and 65535.", true);
        portField.requestFocusInWindow();
        return;
    }

    // All local validation passed. Connect to the server.
    connectButton.setEnabled(false);
    connectButton.setText("Connecting…");
    showFeedback("Opening a connection…", false);

    ChatFrame chatFrame = new ChatFrame();

    new SwingWorker<ClientConnection, Void>() {
        @Override
        protected ClientConnection doInBackground() throws IOException {
            ClientConnection connection = new ClientConnection(
                    chatFrame::onMessage,
                    chatFrame::onDisconnected
            );

            try {
                connection.connect(host, port, username);
                return connection;
            } catch (IOException | RuntimeException exception) {
                connection.close();
                throw exception;
            }
        }

        @Override
        protected void done() {
            try {
                chatFrame.attachConnection(get());
                chatFrame.setVisible(true);
                dispose();
            } catch (Exception exception) {
                connectButton.setEnabled(true);
                connectButton.setText("Connect");

                Throwable cause = exception.getCause() == null
                        ? exception
                        : exception.getCause();

                showFeedback(
                        "Unable to connect: " + cause.getMessage(),
                        true
                );
            }
        }
    }.execute();
}


    private void showFeedback(String message, boolean error) {
        feedbackLabel.setText(message);
        feedbackLabel.setForeground(error ? UiTheme.DANGER : UiTheme.MUTED);
    }
}
