package com.networkchat;

import com.networkchat.client.ChatClient;
import com.networkchat.network.NetworkConfig;
import com.networkchat.server.ChatServer;
import com.networkchat.ui.LoginFrame;

/** Shared entry point placeholder until the server/client entry points are integrated. */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        if (args.length > 0 && "server".equalsIgnoreCase(args[0])) {
            ChatServer.main(java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        if (args.length > 0 && "client".equalsIgnoreCase(args[0])) {
            ChatClient.main(java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        if (args.length > 0 && ("gui".equalsIgnoreCase(args[0]) || "ui".equalsIgnoreCase(args[0]))) {
            javax.swing.SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
            return;
        }
        if (args.length == 1 && "help".equalsIgnoreCase(args[0])) {
            System.out.println("Network Chat Application");
            System.out.println("Default endpoint: " + NetworkConfig.DEFAULT_BIND_ADDRESS + ":" + NetworkConfig.DEFAULT_PORT);
            System.out.println("Run with: server [port] [bind-address], client [host] [port] [username], or gui");
            return;
        }
        System.out.println("Usage: java -jar network-chat-application.jar help");
    }
}
