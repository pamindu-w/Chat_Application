package com.networkchat.server;

import com.networkchat.network.MessageProtocol;
import com.networkchat.network.NetworkConfig;

import java.io.IOException;
import java.net.BindException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.channels.ClosedSelectorException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Non-blocking TCP chat server. The selector thread owns all channel and key operations. */
public final class ChatServer implements AutoCloseable {
    private final String bindAddress;
    private final int port;
    private final ClientManager clients = new ClientManager();
    private final MessageBroadcaster broadcaster = new MessageBroadcaster();
    private final Set<ClientSession> sessions = new HashSet<>();
    private ServerSocketChannel serverChannel;
    private Selector selector;
    private ExecutorService workerExecutor;
    private volatile boolean running;
    private volatile boolean eventLoopRunning;

    public ChatServer() { this(NetworkConfig.DEFAULT_BIND_ADDRESS, NetworkConfig.DEFAULT_PORT); }
    public ChatServer(int port) { this(NetworkConfig.DEFAULT_BIND_ADDRESS, port); }

    public ChatServer(String bindAddress, int port) {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port number must be between 1 and 65535, given: " + port);
        }
        this.bindAddress = bindAddress == null || bindAddress.isBlank()
                ? NetworkConfig.DEFAULT_BIND_ADDRESS : bindAddress.trim();
        this.port = port;
    }

    /** Opens, configures and binds the server channel and selector. */
    public synchronized void start() throws IOException {
        if (running) return;
        try {
            selector = Selector.open();
            serverChannel = ServerSocketChannel.open();
            serverChannel.configureBlocking(false);
            serverChannel.bind(new InetSocketAddress(bindAddress, port));
            serverChannel.register(selector, SelectionKey.OP_ACCEPT);
            workerExecutor = Executors.newFixedThreadPool(2, runnable -> {
                Thread thread = new Thread(runnable, "chat-server-worker");
                thread.setDaemon(true);
                return thread;
            });
            running = true;
            System.out.println("[ChatServer] Listening on " + serverChannel.getLocalAddress());
            System.out.println("[ChatServer] TCP / non-blocking NIO / port " + port);
            printNetworkInterfaces();
        } catch (BindException e) {
            cleanupResources();
            System.err.println("[ChatServer ERROR] Port " + port + " is already in use.");
            throw e;
        } catch (IOException | RuntimeException e) {
            cleanupResources();
            throw e;
        }
    }

    /** Runs the blocking selector loop. Call start() first. */
    public void run() throws IOException {
        if (!running || selector == null) throw new IllegalStateException("Server must be started before run()");
        if (eventLoopRunning) throw new IllegalStateException("Server event loop is already running");
        Selector activeSelector = selector;
        eventLoopRunning = true;
        try {
            while (running) {
                activeSelector.select();
                Iterator<SelectionKey> iterator = activeSelector.selectedKeys().iterator();
                while (iterator.hasNext()) {
                    SelectionKey key = iterator.next();
                    iterator.remove();
                    if (!key.isValid()) continue;
                    try {
                        if (key.isAcceptable()) handleAccept();
                        if (key.isValid() && key.isReadable()) handleRead(key);
                        if (key.isValid() && key.isWritable()) handleWrite(key);
                    } catch (IOException | RuntimeException e) {
                        closeSession(key, true);
                    }
                }
            }
        } catch (ClosedSelectorException e) {
            if (running) throw e;
        } finally {
            eventLoopRunning = false;
            if (running) stop();
        }
    }

    /** Accepts one pending client for the Member 1 bootstrap tests/demo. */
    public SocketChannel acceptConnection() throws IOException {
        if (!running || serverChannel == null || !serverChannel.isOpen()) {
            throw new IllegalStateException("Server is not currently running.");
        }
        SocketChannel client = serverChannel.accept();
        if (client != null) {
            client.configureBlocking(false);
            System.out.println("[ChatServer] Accepted TCP connection from: " + client.getRemoteAddress());
        }
        return client;
    }

    public synchronized void stop() {
        if (!running && serverChannel == null && selector == null) return;
        running = false;
        if (selector != null) selector.wakeup();
        cleanupResources();
        System.out.println("[ChatServer] Server stopped and resources released.");
    }

    private void handleAccept() throws IOException {
        SocketChannel channel;
        while ((channel = serverChannel.accept()) != null) {
            channel.configureBlocking(false);
            ClientSession session = new ClientSession(channel, NetworkConfig.BUFFER_SIZE);
            SelectionKey key = channel.register(selector, SelectionKey.OP_READ, session);
            session.key(key);
            sessions.add(session);
            System.out.println("[ChatServer] Accepted client: " + channel.getRemoteAddress());
        }
    }

    private void handleRead(SelectionKey key) throws IOException {
        ClientSession session = (ClientSession) key.attachment();
        ByteBuffer input = session.inputBuffer();
        int bytesRead = session.channel().read(input);
        if (bytesRead == -1) {
            closeSession(key, true);
            return;
        }
        if (bytesRead == 0) return;
        input.flip();
        List<String> lines;
        try {
            lines = session.framer().accept(input);
        } catch (IllegalArgumentException e) {
            queue(session, MessageProtocol.error(e.getMessage()));
            closeSession(key, false);
            return;
        } finally {
            input.compact();
        }
        for (String line : lines) handleClientMessage(session, line);
    }

    private void handleClientMessage(ClientSession session, String line) {
        try {
            MessageProtocol.ClientMessage message = MessageProtocol.parseClientLine(line);
            switch (message.type()) {
                case LOGIN -> handleLogin(session, message.value());
                case CHAT -> handleChat(session, message.value());
                case LOGOUT -> closeSession(session.key(), true);
            }
        } catch (IllegalArgumentException e) {
            queue(session, MessageProtocol.error(e.getMessage()));
        }
    }

    private void handleLogin(ClientSession session, String username) {
        if (session.authenticated()) {
            queue(session, MessageProtocol.error("Already logged in"));
            return;
        }
        if (!clients.add(username, session)) {
            queue(session, MessageProtocol.error("Username already in use"));
            return;
        }
        session.username(username);
        broadcaster.queueForOthers(clients, null, MessageProtocol.join(username));
        System.out.println("[ChatServer] User joined: " + username);
    }

    private void handleChat(ClientSession session, String message) {
        if (!session.authenticated()) {
            queue(session, MessageProtocol.error("Login is required before chatting"));
            return;
        }
        broadcaster.queueForOthers(clients, session, MessageProtocol.broadcastChat(session.username(), message));
        workerExecutor.submit(() -> System.out.println("[ChatServer worker] message from " + session.username()));
    }

    private void handleWrite(SelectionKey key) throws IOException {
        ClientSession session = (ClientSession) key.attachment();
        while (!session.outgoing().isEmpty()) {
            ByteBuffer buffer = session.outgoing().peek();
            session.channel().write(buffer);
            if (buffer.hasRemaining()) return;
            session.outgoing().poll();
        }
        key.interestOps(key.interestOps() & ~SelectionKey.OP_WRITE);
    }

    private void broadcast(String line, ClientSession excluded) {
        for (ClientSession session : sessions) {
            if (session != excluded && session.authenticated()) queue(session, line);
        }
    }

    private void queue(ClientSession session, String line) {
        if (session == null || !session.channel().isOpen()) return;
        session.outgoing().add(ByteBuffer.wrap(line.getBytes(NetworkConfig.CHARSET)));
        SelectionKey key = session.key();
        if (key != null && key.isValid()) key.interestOps(key.interestOps() | SelectionKey.OP_WRITE);
    }

    private void closeSession(SelectionKey key, boolean announceLeave) {
        if (key == null) return;
        ClientSession session = (ClientSession) key.attachment();
        if (session == null) { key.cancel(); return; }
        String username = session.username();
        key.cancel();
        sessions.remove(session);
        if (username != null) clients.remove(username);
        try { session.channel().close(); } catch (IOException ignored) { }
        if (announceLeave && username != null) {
            broadcast(MessageProtocol.leave(username), null);
            System.out.println("[ChatServer] User left: " + username);
        }
    }

    private void cleanupResources() {
        for (ClientSession session : Set.copyOf(sessions)) {
            try { session.channel().close(); } catch (IOException ignored) { }
        }
        sessions.clear();
        for (ClientSession session : Set.copyOf(clients.sessions())) {
            if (session.username() != null) clients.remove(session.username());
        }
        if (workerExecutor != null) {
            workerExecutor.shutdownNow();
            workerExecutor = null;
        }
        if (selector != null) {
            try { selector.close(); } catch (IOException ignored) { }
            selector = null;
        }
        if (serverChannel != null) {
            try { serverChannel.close(); } catch (IOException ignored) { }
            serverChannel = null;
        }
    }

    @Override public void close() { stop(); }
    public ServerSocketChannel serverChannel() { return serverChannel; }
    public String bindAddress() { return bindAddress; }
    public int port() { return port; }
    public int localPort() {
        if (serverChannel != null && serverChannel.isOpen()) {
            try { return ((InetSocketAddress) serverChannel.getLocalAddress()).getPort(); }
            catch (IOException ignored) { }
        }
        return port;
    }
    public boolean isRunning() { return running; }
    public boolean isOpen() { return serverChannel != null && serverChannel.isOpen(); }

    public static void printNetworkInterfaces() {
        System.out.println("[ChatServer] Localhost: 127.0.0.1");
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces != null) for (NetworkInterface networkInterface : Collections.list(interfaces)) {
                if (networkInterface.isUp() && !networkInterface.isLoopback()) {
                    for (InetAddress address : Collections.list(networkInterface.getInetAddresses())) {
                        if (address instanceof Inet4Address) System.out.println("[ChatServer] LAN address: " + address.getHostAddress());
                    }
                }
            }
        } catch (SocketException e) {
            System.err.println("[ChatServer] Unable to enumerate LAN addresses: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        int listeningPort = args.length > 0 ? Integer.parseInt(args[0]) : NetworkConfig.DEFAULT_PORT;
        String host = args.length > 1 ? args[1] : NetworkConfig.DEFAULT_BIND_ADDRESS;
        try (ChatServer server = new ChatServer(host, listeningPort)) {
            Runtime.getRuntime().addShutdownHook(new Thread(server::stop, "chatserver-shutdown-hook"));
            server.start();
            server.run();
        } catch (BindException e) {
            System.err.println("[ChatServer] Port " + listeningPort + " is already in use.");
            System.exit(1);
        } catch (IOException e) {
            System.err.println("[ChatServer] I/O error: " + e.getMessage());
            System.exit(1);
        }
    }
}
