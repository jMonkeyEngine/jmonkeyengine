package com.jme3.network.kernel.ws;

import com.jme3.network.Filter;
import com.jme3.network.kernel.AbstractKernel;
import com.jme3.network.kernel.Endpoint;
import com.jme3.network.kernel.EndpointEvent;
import com.jme3.network.kernel.Envelope;
import com.jme3.network.kernel.KernelException;
import com.jme3.network.message.ClientRegistrationMessage;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import javax.net.ssl.SSLContext;
import org.java_websocket.WebSocket;
import org.java_websocket.WebSocketImpl;
import org.java_websocket.drafts.Draft;
import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.exceptions.InvalidDataException;
import org.java_websocket.exceptions.WebsocketNotConnectedException;
import org.java_websocket.framing.CloseFrame;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.handshake.ServerHandshakeBuilder;
import org.java_websocket.protocols.Protocol;
import org.java_websocket.server.DefaultSSLWebSocketServerFactory;
import org.java_websocket.server.WebSocketServer;

/**
 * Accepts browser clients alongside the native kernels. Each socket has one
 * incoming endpoint and one outgoing view per logical SpiderMonkey channel.
 */
public final class WebSocketKernel extends AbstractKernel {
    private static final int MAX_PENDING = 256;
    private static final int FAST_SEND_LIMIT = 16;
    private final AtomicInteger incoming = new AtomicInteger();
    private final CompletableFuture<Void> started = new CompletableFuture<>();
    private final Listener listener;
    private final int channelCount;
    private final Filter<String> originFilter;
    private final BooleanSupplier hasCapacity;
    private final Filter<ByteBuffer> messageFilter;

    public WebSocketKernel(int port, int channelCount, Filter<String> originFilter, SSLContext tls,
            BooleanSupplier hasCapacity, Filter<ByteBuffer> messageFilter) {
        if (channelCount > WebSocketProtocol.MAX_CHANNELS) {
            throw new KernelException("Too many channels for the WebSocket transport");
        }
        this.channelCount = channelCount;
        this.originFilter = originFilter;
        this.hasCapacity = hasCapacity;
        this.messageFilter = messageFilter;
        listener = new Listener(port);
        if (tls != null) {
            listener.setWebSocketFactory(new DefaultSSLWebSocketServerFactory(tls));
        }
    }

    @Override
    public void initialize() {
        listener.start();
        try {
            started.get(5, TimeUnit.SECONDS);
        } catch (ExecutionException | InterruptedException | TimeoutException error) {
            try {
                terminate();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
            if (error instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new KernelException("Unable to start WebSocket listener on port " + listener.getPort(),
                    error instanceof ExecutionException ? error.getCause() : error);
        }
    }

    @Override
    public void terminate() throws InterruptedException {
        try {
            listener.stop(1000);
        } finally {
            wakeupReader();
        }
    }

    @Override
    public Envelope read() throws InterruptedException {
        Envelope envelope = super.read();
        if (envelope != EVENTS_PENDING) {
            incoming.decrementAndGet();
        }
        return envelope;
    }

    public int getPort() {
        return listener.getPort();
    }

    public Endpoint channel(Endpoint primary, int channel) {
        Peer peer = (Peer) primary;
        return new Peer(peer.socket, peer.id, channel);
    }

    @Override
    public void broadcast(Filter<? super Endpoint> filter, ByteBuffer data, boolean reliable, boolean copy) {
        broadcast(reliable ? WebSocketProtocol.RELIABLE : WebSocketProtocol.FAST, filter, data);
    }

    public void broadcast(int channel, Filter<? super Endpoint> filter, ByteBuffer data) {
        byte[] frame = null;
        for (WebSocket socket : listener.getConnections()) {
            Peer peer = socket.getAttachment();
            if (peer != null && socket.isOpen() && (filter == null || filter.apply(peer))) {
                if (frame == null) {
                    frame = WebSocketProtocol.encode(channel, data);
                }
                peer.write(frame);
            }
        }
    }

    private boolean acceptsOrigin(ClientHandshake request) {
        String origin = request.getFieldValue("Origin");
        if (originFilter != null) {
            return originFilter.apply(origin);
        }
        if (origin.isEmpty()) {
            return true;
        }
        try {
            URI source = URI.create(origin);
            String host = URI.create("http://" + request.getFieldValue("Host")).getHost();
            return host != null && host.equalsIgnoreCase(source.getHost())
                    && ("http".equals(source.getScheme()) || "https".equals(source.getScheme()));
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    private final class Listener extends WebSocketServer {
        private Listener(int port) {
            super(new InetSocketAddress(port), 1, Collections.singletonList(new Draft_6455(
                    Collections.emptyList(),
                    Collections.singletonList(new Protocol(WebSocketProtocol.SUBPROTOCOL)),
                    WebSocketProtocol.MAX_FRAME)));
            setDaemon(true);
            setReuseAddr(true);
            setTcpNoDelay(true);
        }

        @Override
        public void onStart() {
            started.complete(null);
        }

        @Override
        public void onError(WebSocket socket, Exception error) {
            if (socket != null || !started.completeExceptionally(error)) {
                reportError(error);
            }
        }

        @Override
        public ServerHandshakeBuilder onWebsocketHandshakeReceivedAsServer(WebSocket socket, Draft draft,
                ClientHandshake request) throws InvalidDataException {
            if (!hasCapacity.getAsBoolean()) {
                throw new InvalidDataException(CloseFrame.TRY_AGAIN_LATER, "Server full");
            }
            if (!acceptsOrigin(request)) {
                throw new InvalidDataException(CloseFrame.POLICY_VALIDATION, "Origin not allowed");
            }
            return super.onWebsocketHandshakeReceivedAsServer(socket, draft, request);
        }

        @Override
        public void onOpen(WebSocket socket, ClientHandshake request) {
            Peer peer = new Peer(socket, nextEndpointId(), WebSocketProtocol.RELIABLE);
            socket.setAttachment(peer);
            addEvent(EndpointEvent.createAdd(WebSocketKernel.this, peer));
            wakeupReader();
        }

        @Override
        public void onClose(WebSocket socket, int code, String reason, boolean remote) {
            Peer peer = socket.getAttachment();
            if (peer != null) {
                addEvent(EndpointEvent.createRemove(WebSocketKernel.this, peer));
                wakeupReader();
            }
        }

        @Override
        public void onMessage(WebSocket socket, String text) {
            socket.close(CloseFrame.REFUSE, "Binary messages required");
        }

        @Override
        public void onMessage(WebSocket socket, ByteBuffer frame) {
            Peer peer = socket.getAttachment();
            if (peer == null || !socket.isOpen()) {
                return;
            }
            try {
                int channel = WebSocketProtocol.readChannel(frame, channelCount);
                short type = frame.getShort(frame.position() + 2);
                boolean registration = type == ClientRegistrationMessage.SERIALIZER_ID;
                if (registration == peer.registered
                        || (registration && channel != WebSocketProtocol.RELIABLE)) {
                    socket.close(CloseFrame.PROTOCOL_ERROR, "Expected a single reliable registration");
                    return;
                }
                if (messageFilter != null) {
                    ByteBuffer message = frame.asReadOnlyBuffer();
                    message.getShort();
                    if (!messageFilter.apply(message.slice())) {
                        socket.close(CloseFrame.POLICY_VALIDATION, "Message not allowed");
                        return;
                    }
                }
                if (incoming.incrementAndGet() > MAX_PENDING) {
                    incoming.decrementAndGet();
                    if (channel != WebSocketProtocol.FAST) {
                        socket.close(CloseFrame.TRY_AGAIN_LATER, "Receive queue full");
                    }
                    return;
                }
                peer.registered = true;
                byte[] payload = new byte[frame.remaining()];
                frame.get(payload);
                addEnvelope(new Envelope(peer, payload, channel != WebSocketProtocol.FAST));
            } catch (IllegalArgumentException invalid) {
                socket.close(CloseFrame.PROTOCOL_ERROR, invalid.getMessage());
            }
        }
    }

    private final class Peer implements Endpoint {
        private final WebSocket socket;
        private final long id;
        private final int channel;
        private final String address;
        private boolean registered;

        private Peer(WebSocket socket, long id, int channel) {
            this.socket = socket;
            this.id = id;
            this.channel = channel;
            this.address = String.valueOf(socket.getRemoteSocketAddress());
        }

        @Override
        public long getId() {
            return id;
        }

        @Override
        public String getAddress() {
            return address;
        }

        @Override
        public WebSocketKernel getKernel() {
            return WebSocketKernel.this;
        }

        @Override
        public boolean isConnected() {
            return socket.isOpen();
        }

        @Override
        public void send(ByteBuffer data) {
            write(WebSocketProtocol.encode(channel, data));
        }

        private void write(byte[] frame) {
            // Do not queue stale updates behind a slow consumer.
            if (socket instanceof WebSocketImpl) {
                int pending = ((WebSocketImpl) socket).outQueue.size();
                if (pending >= MAX_PENDING) {
                    socket.close(CloseFrame.POLICY_VALIDATION, "Send queue full");
                    return;
                }
                if (frame[0] == WebSocketProtocol.FAST && pending >= FAST_SEND_LIMIT) {
                    return;
                }
            }
            try {
                socket.send(frame);
            } catch (WebsocketNotConnectedException closed) {
                // A concurrent disconnect is reported by the listener.
            }
        }

        @Override
        public void close() {
            socket.close();
        }

        @Override
        public void close(boolean flushData) {
            close();
        }
    }
}
