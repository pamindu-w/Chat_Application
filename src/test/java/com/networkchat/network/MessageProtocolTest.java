package com.networkchat.network;

import java.nio.ByteBuffer;
import java.util.List;

/** Contract tests for validation, protocol parsing and split TCP framing. */
public final class MessageProtocolTest {
    private MessageProtocolTest() {
    }

    public static void main(String[] args) {
        require("LOGIN|Alice\n".equals(MessageProtocol.login("Alice")), "login encoding");
        require("CHAT|Hello\n".equals(MessageProtocol.chat("Hello")), "chat encoding");
        require(MessageProtocol.parseClientLine("LOGOUT").type() == MessageProtocol.ClientMessageType.LOGOUT,
                "logout parsing");
        require("CHAT|Alice|Hello".equals(
                        MessageProtocol.broadcastChat("Alice", "Hello").trim()), "server chat encoding");

        LineFramer framer = new LineFramer();
        require(framer.accept(ByteBuffer.wrap("CHAT|part".getBytes(NetworkConfig.CHARSET))).isEmpty(),
                "incomplete line should wait");
        List<String> lines = framer.accept(ByteBuffer.wrap("1\nJOIN|Bob\n".getBytes(NetworkConfig.CHARSET)));
        require(lines.equals(List.of("CHAT|part1", "JOIN|Bob")), "split and combined frames");

        expectInvalid(() -> MessageProtocol.login("Bad|Name"));
        expectInvalid(() -> MessageProtocol.chat(" "));
        expectInvalid(() -> MessageProtocol.parseClientLine("UNKNOWN|value"));
        expectInvalid(() -> MessageProtocol.chat("x".repeat(NetworkConfig.MAX_MESSAGE_LENGTH + 1)));
        System.out.println("ALL_PROTOCOL_TESTS_PASSED");
    }

    private static void expectInvalid(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Expected validation failure");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
