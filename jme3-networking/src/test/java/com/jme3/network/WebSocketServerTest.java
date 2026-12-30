package com.jme3.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jme3.network.base.protocol.SerializerMessageProtocol;
import com.jme3.network.kernel.KernelException;
import com.jme3.network.kernel.ws.WebSocketProtocol;
import com.jme3.network.message.ChannelInfoMessage;
import com.jme3.network.message.ClientRegistrationMessage;
import com.jme3.network.message.SerializerRegistrationsMessage;
import com.jme3.network.serializing.Serializable;
import com.jme3.network.serializing.Serializer;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.ByteBuffer;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Exercises the wire protocol with the JDK's independent WebSocket client.
 */
@Timeout(20)
class WebSocketServerTest {
    private final SerializerMessageProtocol protocol = new SerializerMessageProtocol();
    private Server server;
    private Client nativeClient;
    private WebSocket socket;

    @AfterEach
    void shutdown() {
        if (socket != null) {
            socket.abort();
        }
        if (nativeClient != null && nativeClient.isStarted()) {
            nativeClient.close();
        }
        if (server != null && server.isRunning()) {
            server.close();
        }
        Serializer.initialize();
    }

    @Test
    void defaultPortAndOptOut() throws IOException {
        server = Network.createServer(5110);
        assertTrue(server.isWebSocketEnabled());
        assertEquals(5111, server.getWebSocketPort());
        assertEquals(65534, WebSocketProtocol.defaultPort(65535));
        server.setWebSocketEnabled(false);
        assertEquals(-1, server.getWebSocketPort());
        server = Network.createServer(0, -1);
        server.setWebSocketEnabled(false);
        server.start();
        assertTrue(server.isRunning());
        assertFalse(server.isWebSocketEnabled());
        assertThrows(IllegalStateException.class, () -> server.setWebSocketPort(0));
    }

    @Test
    void explicitPortFailureReleasesTheNativeListener() throws IOException {
        try (ServerSocket occupied = new ServerSocket(0)) {
            int port = freePort();
            server = Network.createServer(port, -1);
            server.setWebSocketPort(occupied.getLocalPort());
            assertThrows(KernelException.class, server::start);
            assertFalse(server.isRunning());
            try (ServerSocket released = new ServerSocket(port)) {
                assertTrue(released.isBound());
            }
        }
    }

    @Test
    void automaticPortConflictKeepsNativeChannels() throws IOException {
        int port = freePort();
        server = Network.createServer(port, -1);
        server.addChannel(WebSocketProtocol.defaultPort(port));
        server.start();
        assertFalse(server.isWebSocketEnabled());
        assertTrue(server.isRunning());
    }

    @Test
    void connectionLimitMustBeNonNegativeAndSetBeforeStart() throws IOException {
        server = Network.createServer(0, -1);
        server.setWebSocketEnabled(false);
        assertThrows(IllegalArgumentException.class, () -> server.setConnectionLimit(-1));
        server.setConnectionLimit(0);
        server.start();
        assertThrows(IllegalStateException.class, () -> server.setConnectionLimit(1));
    }

    @Test
    void pendingTcpConnectionReservesAndReleasesASharedSlot() throws Exception {
        int port = freePort();
        server = Network.createServer(port, -1);
        server.setWebSocketPort(0);
        server.setConnectionLimit(1);
        server.start();

        try (Socket pending = new Socket("127.0.0.1", port)) {
            assertTcpRefused(pending.getPort());
            assertWebSocketRefused();
            assertFalse(server.hasConnections());
        }

        // The TCP selector may still be processing the close when the upgrade arrives.
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (true) {
            try {
                socket = connectWebSocket(new Frames());
                break;
            } catch (ExecutionException error) {
                if (!(error.getCause() instanceof WebSocketHandshakeException)
                        || System.nanoTime() >= deadline) {
                    throw error;
                }
                Thread.sleep(10);
            }
        }
        assertFalse(server.hasConnections());
        assertWebSocketRefused();
        assertTcpRefused(port);
    }

    @Test
    void sharedServerPreservesChannelsAndFilters() throws Exception {
        int port = freePort();
        int udp = freeUdpPort();
        server = Network.createServer(port, udp);
        server.addChannel(freePort());
        server.setConnectionLimit(2);
        server.setWebSocketPort(0);
        Serializer.registerClass(Pose.class);
        BlockingQueue<Message> received = new LinkedBlockingQueue<>();
        server.addMessageListener((HostedConnection source, Message message) -> received.add(message),
                Pose.class);
        server.start();

        nativeClient = Network.connectToServer("127.0.0.1", port, udp);
        BlockingQueue<Message> nativeMessages = new LinkedBlockingQueue<>();
        nativeClient.addMessageListener((Client source, Message message) -> nativeMessages.add(message),
                Pose.class);
        nativeClient.start();
        nativeClient.send(new Pose());
        assertTrue(take(received).isReliable());
        nativeClient.send(new Pose().setReliable(false));
        assertFalse(take(received).isReliable());

        Frames frames = new Frames();
        socket = connectWebSocket(frames);
        ClientRegistrationMessage registration = new ClientRegistrationMessage();
        registration.setGameName(Network.DEFAULT_GAME_NAME);
        registration.setVersion(Network.DEFAULT_VERSION);
        send(0, registration);
        assertTrue(frames.read(0) instanceof ChannelInfoMessage);
        final int id = (int) ((ClientRegistrationMessage) frames.read(0)).getId();
        assertTrue(frames.read(0) instanceof SerializerRegistrationsMessage);
        assertEquals(-1, ((ClientRegistrationMessage) frames.read(0)).getId());
        assertEquals(2, server.getConnections().size());
        assertWebSocketRefused();
        assertTcpRefused(port);

        send(0, new Pose());
        send(1, new Pose());
        send(2, new Pose());
        assertTrue(take(received).isReliable());
        assertFalse(take(received).isReliable());
        assertTrue(take(received).isReliable());

        HostedConnection browser = server.getConnection(id);
        browser.send(new Pose().setReliable(false));
        browser.send(0, new Pose());
        assertTrue(frames.read(1) instanceof Pose);
        assertTrue(frames.read(2) instanceof Pose);
        server.broadcast((HostedConnection peer) -> peer == browser, new Pose(3));
        server.broadcast(new Pose(4));
        assertEquals(3, ((Pose) frames.read(0)).value);
        assertEquals(4, ((Pose) frames.read(0)).value);
        assertEquals(4, ((Pose) take(nativeMessages)).value);
        server.broadcast(new Pose().setReliable(false));
        assertTrue(frames.read(1) instanceof Pose);
        assertFalse(take(nativeMessages).isReliable());
    }

    @Test
    void reliableOnlyServerFallsBackForFastMessages() throws Exception {
        int port = freePort();
        server = Network.createServer(port, -1);
        server.setWebSocketEnabled(false);
        Serializer.registerClass(Pose.class);
        BlockingQueue<Message> requests = new LinkedBlockingQueue<>();
        server.addMessageListener((HostedConnection source, Message message) -> {
            requests.add(message);
            source.send(new Pose().setReliable(false));
        }, Pose.class);
        server.start();
        NetworkClient client = Network.createClient();
        client.connectToServer("127.0.0.1", port, -1);
        nativeClient = client;
        BlockingQueue<Message> replies = new LinkedBlockingQueue<>();
        client.addMessageListener((Client source, Message message) -> replies.add(message), Pose.class);
        client.start();
        client.send(new Pose().setReliable(false));
        assertTrue(take(requests).isReliable());
        assertTrue(take(replies).isReliable());
    }

    @Test
    void framePreservesTheBufferAndRequiresAnExactMessageLength() {
        ByteBuffer packet = ByteBuffer.wrap(new byte[]{9, 0, 2, 0, 1});
        packet.position(1);
        byte[] bytes = WebSocketProtocol.encode(255, packet);
        assertEquals(1, packet.position());
        assertEquals(255, WebSocketProtocol.readChannel(ByteBuffer.wrap(bytes), 256));
        assertThrows(IllegalArgumentException.class,
                () -> WebSocketProtocol.readChannel(ByteBuffer.wrap(bytes), 2));
        bytes[2] = 3;
        assertThrows(IllegalArgumentException.class,
                () -> WebSocketProtocol.readChannel(ByteBuffer.wrap(bytes), 256));
    }

    private WebSocket connectWebSocket(Frames frames) throws Exception {
        URI uri = URI.create("ws://127.0.0.1:" + server.getWebSocketPort());
        return HttpClient.newHttpClient().newWebSocketBuilder().subprotocols(WebSocketProtocol.SUBPROTOCOL)
                .buildAsync(uri, frames).get(5, TimeUnit.SECONDS);
    }

    private void assertWebSocketRefused() {
        ExecutionException error = assertThrows(ExecutionException.class,
                () -> connectWebSocket(new Frames()));
        assertTrue(error.getCause() instanceof WebSocketHandshakeException);
    }

    private static void assertTcpRefused(int port) throws IOException {
        try (Socket excess = new Socket("127.0.0.1", port)) {
            excess.setSoTimeout(3000);
            assertEquals(-1, excess.getInputStream().read());
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket probe = new ServerSocket(0)) {
            return probe.getLocalPort();
        }
    }

    private static int freeUdpPort() throws IOException {
        try (DatagramSocket probe = new DatagramSocket(0)) {
            return probe.getLocalPort();
        }
    }

    private void send(int channel, Message message) throws Exception {
        byte[] frame = WebSocketProtocol.encode(channel, protocol.toByteBuffer(message, null));
        socket.sendBinary(ByteBuffer.wrap(frame), true).get(5, TimeUnit.SECONDS);
    }

    private static <T> T take(BlockingQueue<T> queue) throws InterruptedException {
        T event = queue.poll(5, TimeUnit.SECONDS);
        assertNotNull(event);
        return event;
    }

    @Serializable
    public static final class Pose extends AbstractMessage {
        private int value;

        public Pose() {
        }

        private Pose(int value) {
            this.value = value;
        }
    }

    private final class Frames implements WebSocket.Listener {
        private final BlockingQueue<ByteBuffer> frames = new LinkedBlockingQueue<>();
        private ByteBuffer pending = ByteBuffer.allocate(WebSocketProtocol.MAX_FRAME);

        @Override
        public CompletionStage<?> onBinary(WebSocket socket, ByteBuffer bytes, boolean last) {
            pending.put(bytes);
            if (last) {
                frames.add(pending.flip());
                pending = ByteBuffer.allocate(WebSocketProtocol.MAX_FRAME);
            }
            socket.request(1);
            return null;
        }

        private Message read(int expectedChannel) throws InterruptedException {
            ByteBuffer frame = take(frames);
            assertEquals(expectedChannel, WebSocketProtocol.readChannel(frame, 3));
            frame.getShort();
            return protocol.toMessage(frame.slice());
        }
    }
}
