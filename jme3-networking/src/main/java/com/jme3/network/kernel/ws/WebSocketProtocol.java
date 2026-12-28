package com.jme3.network.kernel.ws;

import com.jme3.network.base.protocol.SerializerMessageProtocol;
import java.nio.ByteBuffer;

/**
 * One binary WebSocket message carries a channel byte and one length-prefixed SpiderMonkey message.
 */
public final class WebSocketProtocol {
    public static final String SUBPROTOCOL = "jme-spidermonkey-v1";
    public static final int RELIABLE = 0;
    public static final int FAST = 1;
    public static final int FIRST_EXTRA = 2;
    public static final int MAX_CHANNELS = 256;
    public static final int MAX_FRAME = SerializerMessageProtocol.MAX_MESSAGE_SIZE + 3;

    private WebSocketProtocol() {
    }

    /**
     * Resolves the same listening port at both ends, including the top of the TCP port range.
     */
    public static int defaultPort(int tcpPort) {
        if (tcpPort < 1 || tcpPort > 65535) {
            throw new IllegalArgumentException("Invalid TCP port: " + tcpPort);
        }
        return tcpPort == 65535 ? 65534 : tcpPort + 1;
    }

    /**
     * Copies the remaining bytes, leaving the shared source buffer untouched.
     */
    public static byte[] encode(int channel, ByteBuffer data) {
        if (channel < 0 || channel >= MAX_CHANNELS || data.remaining() > MAX_FRAME - 1) {
            throw new IllegalArgumentException("Invalid WebSocket channel or message size");
        }
        byte[] frame = new byte[1 + data.remaining()];
        frame[0] = (byte) channel;
        data.duplicate().get(frame, 1, frame.length - 1);
        return frame;
    }

    /**
     * Validates one complete frame and leaves the buffer positioned on the two-byte length.
     */
    public static int readChannel(ByteBuffer frame, int channelCount) {
        if (frame.remaining() < 5 || frame.remaining() > MAX_FRAME) {
            throw new IllegalArgumentException("Invalid WebSocket frame size");
        }
        int channel = Byte.toUnsignedInt(frame.get());
        if (channel >= channelCount || frame.getShort(frame.position()) != frame.remaining() - 2) {
            throw new IllegalArgumentException("Invalid WebSocket channel or length");
        }
        return channel;
    }
}
