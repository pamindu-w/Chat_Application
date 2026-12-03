package com.networkchat.network;

import com.networkchat.model.ChatMessage;

import java.time.Instant;

/** Protocol encoding/parsing boundary. Fields containing delimiters are rejected in v1. */
public final class MessageProtocol {
    public enum ClientMessageType { LOGIN, CHAT, LOGOUT }

    public record ClientMessage(ClientMessageType type, String value) {
    }

    private MessageProtocol() {
    }

    public static String login(String username) {
        return "LOGIN|" + validUsername(username) + "\n";
    }

    public static String chat(String message) {
        return "CHAT|" + validField(message, "message", NetworkConfig.MAX_MESSAGE_LENGTH) + "\n";
    }

    public static String logout() {
        return "LOGOUT\n";
    }

    public static String join(String username) {
        return "JOIN|" + validUsername(username) + "\n";
    }

    public static String broadcastChat(String username, String message) {
        return "CHAT|"
                + validField(username, "username", NetworkConfig.MAX_USERNAME_LENGTH)
                + "|"
                + validField(message, "message", NetworkConfig.MAX_MESSAGE_LENGTH)
                + "\n";
    }

    public static String leave(String username) {
        return "LEAVE|" + validUsername(username) + "\n";
    }

    public static String error(String reason) {
        return "ERROR|" + validField(reason, "error reason", NetworkConfig.MAX_MESSAGE_LENGTH) + "\n";
    }

    public static ClientMessage parseClientLine(String line) {
        if (line == null || line.isBlank()) {
            throw new IllegalArgumentException("Message cannot be empty");
        }
        String[] fields = line.split("\\|", -1);
        return switch (fields[0]) {
            case "LOGIN" -> {
    requireFields(fields, 2);
    yield new ClientMessage(
            ClientMessageType.LOGIN,
            validUsername(fields[1])
    );
}
            case "CHAT" -> {
                requireFields(fields, 2);
                yield new ClientMessage(ClientMessageType.CHAT,
                        validField(fields[1], "message", NetworkConfig.MAX_MESSAGE_LENGTH));
            }
            case "LOGOUT" -> {
                requireFields(fields, 1);
                yield new ClientMessage(ClientMessageType.LOGOUT, "");
            }
            default -> throw new IllegalArgumentException("Unknown client message type: " + fields[0]);
        };
    }

    public static ChatMessage parseServerLine(String line) {
        if (line == null || line.isBlank()) {
            throw new IllegalArgumentException("Message cannot be empty");
        }
        String[] fields = line.split("\\|", -1);
        return switch (fields[0]) {
            case "JOIN", "LEAVE" -> {
                requireFields(fields, 2);
                yield new ChatMessage(ChatMessage.Type.valueOf(fields[0]), fields[1], "", Instant.now());
            }
            case "CHAT" -> {
                requireFields(fields, 3);
                yield new ChatMessage(ChatMessage.Type.CHAT, fields[1], fields[2], Instant.now());
            }
            case "ERROR" -> {
                requireFields(fields, 2);
                yield new ChatMessage(ChatMessage.Type.ERROR, "", fields[1], Instant.now());
            }
            default -> throw new IllegalArgumentException("Unknown server message type: " + fields[0]);
        };
    }

    private static String validField(String value, String name, int maxLength) {
    if (value == null || value.isBlank() || value.length() > maxLength
            || value.indexOf('|') >= 0
            || value.indexOf('\n') >= 0
            || value.indexOf('\r') >= 0) {
        throw new IllegalArgumentException("Invalid " + name);
    }

    return value;
}

private static String validUsername(String username) {
    if (username == null || username.isBlank()) {
        throw new IllegalArgumentException("Username cannot be empty.");
    }

    if (username.length() > NetworkConfig.MAX_USERNAME_LENGTH) {
        throw new IllegalArgumentException(
                "Username cannot exceed 24 characters.");
    }

    if (!username.matches("[A-Za-z0-9_]+")) {
        throw new IllegalArgumentException(
                "Username can contain only letters, numbers, and underscores.");
    }

    return username;
}

    private static void requireFields(String[] fields, int expected) {
        if (fields.length != expected) {
            throw new IllegalArgumentException("Expected " + expected + " protocol fields");
        }
    }
}
