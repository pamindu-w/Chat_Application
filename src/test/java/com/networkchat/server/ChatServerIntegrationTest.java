package com.networkchat.server;

import com.networkchat.client.ClientConnection;
import com.networkchat.model.ChatMessage;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** End-to-end smoke test for the real selector server and two real NIO clients. */
public final class ChatServerIntegrationTest {
    private ChatServerIntegrationTest() {
    }

    public static void main(String[] args) throws Exception {
        int port = 5065;
        Thread serverThread = null;
        try (ChatServer server = new ChatServer("127.0.0.1", port)) {
            server.start();
            serverThread = new Thread(() -> {
                try {
                    server.run();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }, "integration-test-server");
            serverThread.start();

            LinkedBlockingQueue<ChatMessage> aliceMessages = new LinkedBlockingQueue<>();
            LinkedBlockingQueue<ChatMessage> bobMessages = new LinkedBlockingQueue<>();
            try (ClientConnection alice = new ClientConnection(aliceMessages::offer);
                 ClientConnection bob = new ClientConnection(bobMessages::offer)) {
                alice.connect("127.0.0.1", port, "Alice");
                bob.connect("127.0.0.1", port, "Bob");

                requireMessage(aliceMessages, ChatMessage.Type.JOIN, "Alice");
                requireMessage(aliceMessages, ChatMessage.Type.JOIN, "Bob");
                requireMessage(bobMessages, ChatMessage.Type.JOIN, "Bob");

                alice.sendChatMessage("Hello Bob");
                ChatMessage received = requireMessage(bobMessages, ChatMessage.Type.CHAT, "Alice");
                require("Hello Bob".equals(received.body()), "Chat body was not preserved");

                LinkedBlockingQueue<ChatMessage> duplicateMessages = new LinkedBlockingQueue<>();
                try (ClientConnection duplicate = new ClientConnection(duplicateMessages::offer)) {
                    duplicate.connect("127.0.0.1", port, "Bob");
                    requireMessage(duplicateMessages, ChatMessage.Type.ERROR, "Username already in use");
                }
            }
            System.out.println("ALL_SERVER_INTEGRATION_TESTS_PASSED");
        } finally {
            if (serverThread != null) {
                serverThread.join(3000);
            }
        }
    }

    private static ChatMessage requireMessage(
            LinkedBlockingQueue<ChatMessage> messages,
            ChatMessage.Type expectedType,
            String expectedValue
    ) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            ChatMessage message = messages.poll(200, TimeUnit.MILLISECONDS);
            if (message == null) continue;
            boolean matches = message.type() == expectedType
                    && (expectedType == ChatMessage.Type.CHAT
                    ? expectedValue.equals(message.username())
                    : expectedValue.equals(expectedType == ChatMessage.Type.ERROR
                    ? message.body() : message.username()));
            if (matches) return message;
        }
        throw new AssertionError("Did not receive expected " + expectedType + " message: " + expectedValue
                + "; remaining messages=" + messages);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
