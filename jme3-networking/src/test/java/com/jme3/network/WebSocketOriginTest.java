package com.jme3.network;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.jme3.network.kernel.ws.WebSocketProtocol;
import com.jme3.network.serializing.Serializer;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Verifies the server's origin policy during the WebSocket handshake.
 */
class WebSocketOriginTest {
    private static final String GAME_SITE = "https://game.example";
    private final HttpClient client = HttpClient.newHttpClient();
    private Server server;

    @BeforeEach
    void createServer() throws IOException {
        server = Network.createServer(0, -1);
    }

    @AfterEach
    void shutdown() {
        if (server != null && server.isRunning()) {
            server.close();
        }
        Serializer.initialize();
    }

    @Test
    void allowsCrossOriginByDefault() throws Exception {
        server.start();
        connect(GAME_SITE);
    }

    @Test
    void explicitFilterControlsTheHandshake() throws Exception {
        server.setWebSocketOriginFilter(GAME_SITE::equals);
        server.start();
        connect(GAME_SITE);
        ExecutionException error = assertThrows(ExecutionException.class,
                () -> connect("https://other.example"));
        assertInstanceOf(WebSocketHandshakeException.class, error.getCause());
    }

    private void connect(String origin) throws Exception {
        URI uri = URI.create("ws://127.0.0.1:" + server.getWebSocketPort());
        WebSocket socket = client.newWebSocketBuilder()
                .header("Origin", origin)
                .subprotocols(WebSocketProtocol.SUBPROTOCOL)
                .buildAsync(uri, new WebSocket.Listener() {})
                .get(5, TimeUnit.SECONDS);
        socket.abort();
    }
}
