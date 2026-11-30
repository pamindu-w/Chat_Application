package com.networkchat.server;

import com.networkchat.client.ClientConnection;
import com.networkchat.model.ChatMessage;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Verifies that one selector server broadcasts a message to two other clients. */
public final class ThreeClientChatTest {
    private ThreeClientChatTest() {
    }

    public static void main(String[] args) throws Exception {
        int port = 5066;
        try (ChatServer server = new ChatServer("127.0.0.1", port)) {
            server.start();
            Thread serverThread = new Thread(() -> {
                try {
                    server.run();
                } catch (Exception e) {
                    if (server.isRunning()) throw new RuntimeException(e);
                }
            }, "three-client-test-server");
            serverThread.start();

            LinkedBlockingQueue<ChatMessage> aliceMessages = new LinkedBlockingQueue<>();
            LinkedBlockingQueue<ChatMessage> bobMessages = new LinkedBlockingQueue<>();
            LinkedBlockingQueue<ChatMessage> charlieMessages = new LinkedBlockingQueue<>();
            try (ClientConnection alice = new ClientConnection(aliceMessages::offer);
                 ClientConnection bob = new ClientConnection(bobMessages::offer);
                 ClientConnection charlie = new ClientConnection(charlieMessages::offer)) {
                alice.connect("127.0.0.1", port, "Alice");
                bob.connect("127.0.0.1", port, "Bob");
                charlie.connect("127.0.0.1", port, "Charlie");
                await(bobMessages, ChatMessage.Type.JOIN, "Bob");
                await(charlieMessages, ChatMessage.Type.JOIN, "Charlie");
                alice.sendChatMessage("hello everyone");
                requireChat(bobMessages, "Alice", "hello everyone");
                requireChat(charlieMessages, "Alice", "hello everyone");
            }
            server.stop();
            serverThread.join(3000);
        }
        System.out.println("ALL_THREE_CLIENT_TESTS_PASSED");
    }

    private static void requireChat(LinkedBlockingQueue<ChatMessage> messages, String sender, String body)
            throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            ChatMessage message = messages.poll(200, TimeUnit.MILLISECONDS);
            if (message != null && message.type() == ChatMessage.Type.CHAT
                    && sender.equals(message.username()) && body.equals(message.body())) return;
        }
        throw new AssertionError("Expected chat from " + sender);
    }

    private static void await(LinkedBlockingQueue<ChatMessage> messages, ChatMessage.Type type, String username)
            throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            ChatMessage message = messages.poll(200, TimeUnit.MILLISECONDS);
            if (message != null && message.type() == type && username.equals(message.username())) return;
        }
        throw new AssertionError("Expected " + type + " for " + username);
    }
}
