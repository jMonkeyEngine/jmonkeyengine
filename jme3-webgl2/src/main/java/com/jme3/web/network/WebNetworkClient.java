package com.jme3.web.network;

import com.jme3.network.ClientStateListener.DisconnectInfo;
import com.jme3.network.Message;
import com.jme3.network.Network;
import com.jme3.network.NetworkClient;
import com.jme3.network.base.DefaultClient;
import com.jme3.network.kernel.ws.WebSocketProtocol;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSPromise;
import org.teavm.jso.dom.events.MessageEvent;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.websocket.CloseEvent;
import org.teavm.jso.websocket.WebSocket;

/**
 * Uses one browser WebSocket for all SpiderMonkey channels.
 */
public final class WebNetworkClient extends DefaultClient implements NetworkClient {
    private static final int OPEN = 1;
    private static final int FAST_QUEUE_LIMIT = 256 * 1024;
    private static final int QUEUE_LIMIT = 4 * 1024 * 1024;

    private WebSocket socket;
    private boolean fast;
    private int channelCount = WebSocketProtocol.FIRST_EXTRA;

    private WebNetworkClient(String gameName, int version) {
        super(gameName, version);
    }

    /**
     * Provides the browser transport when the application includes SpiderMonkey.
     */
    public static final class Factory implements Network.WebClientFactory {
        @Override
        public NetworkClient create(String gameName, int version) {
            return new WebNetworkClient(gameName, version);
        }
    }

    @Override
    public void connectToServer(String host, int port, int remoteUdpPort) throws IOException {
        if (socket != null) {
            throw new IllegalStateException("Client already has a connection");
        }
        fast = remoteUdpPort != -1;
        try {
            String url = endpoint(host, WebSocketProtocol.defaultPort(port));
            socket = new WebSocket(url, WebSocketProtocol.SUBPROTOCOL);
            socket.setBinaryType("arraybuffer");
            socket.onMessage(this::receive);
            WebSocket opening = socket;
            socket.onClose((CloseEvent event) -> {
                if (socket == opening) {
                    disconnected(event);
                }
            });
            open(socket).await();
        } catch (RuntimeException error) {
            if (socket != null) {
                socket.close();
                socket = null;
            }
            throw new IOException("Unable to open WebSocket to " + host, error);
        }
    }

    @Override
    public void connectToServer(InetAddress address, int port, int remoteUdpPort) {
        throw new UnsupportedOperationException("Use a host name or WebSocket URL in the browser");
    }

    @Override
    public void start() {
        checkOpen();
        super.start();
    }

    private void checkOpen() {
        if (socket == null || socket.getReadyState() != OPEN) {
            throw new IllegalStateException("WebSocket is not open");
        }
    }

    @Override
    protected int channelCount() {
        return channelCount;
    }

    @Override
    protected boolean hasFastChannel() {
        return fast;
    }

    @Override
    protected void configureChannels(long tempId, int[] ports) {
        channelCount = WebSocketProtocol.FIRST_EXTRA + ports.length;
    }

    @Override
    protected void writeChannel(int channel, ByteBuffer buffer) {
        checkOpen();
        if (channel == WebSocketProtocol.FAST && socket.getBufferedAmount() >= FAST_QUEUE_LIMIT) {
            return;
        }
        if (socket.getBufferedAmount() >= QUEUE_LIMIT) {
            throw new IllegalStateException("WebSocket send queue is full");
        }
        socket.send(Int8Array.copyFromJavaArray(WebSocketProtocol.encode(channel, buffer)));
    }

    private void receive(MessageEvent event) {
        if (!isStarted()) {
            return;
        }
        try {
            ByteBuffer frame = ByteBuffer.wrap(new Int8Array(event.getDataAsArray()).copyToJavaArray());
            int channel = WebSocketProtocol.readChannel(frame, channelCount);
            frame.getShort();
            Message message = decodeMessage(frame.slice());
            message.setReliable(channel != WebSocketProtocol.FAST);
            dispatch(message);
        } catch (RuntimeException error) {
            handleError(error);
        }
    }

    private void disconnected(CloseEvent event) {
        DisconnectInfo info = new DisconnectInfo();
        info.reason = "WebSocket closed (" + event.getCode() + ") " + event.getReason();
        closeConnections(info);
    }

    @Override
    protected void closeConnections(DisconnectInfo info) {
        try {
            super.closeConnections(info);
        } finally {
            if (socket != null && socket.getReadyState() == OPEN) {
                socket.close();
            }
        }
    }

    @JSBody(params = {"host", "port"}, script = ""
            + "if (/^wss?:/.test(host)) return new URL(host).href;"
            + "const name = host.includes(':') && !host.startsWith('[') ? '[' + host + ']' : host;"
            + "return (location.protocol === 'https:' ? 'wss://' : 'ws://') + name + ':' + port + '/';")
    private static native String endpoint(String host, int port);

    @JSBody(params = "socket", script = ""
            + "return new Promise((resolve, reject) => {"
            + "socket.addEventListener('open', () => resolve(socket), {once:true});"
            + "socket.addEventListener('error', () => reject(new Error('WebSocket connection failed')),"
            + " {once:true});"
            + "});")
    private static native JSPromise<JSObject> open(WebSocket socket);
}
