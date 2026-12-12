package youngzz1k.codex.context;

import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;

interface IpcConnection extends Closeable {
    boolean isOpen();

    String readFrame() throws IOException;

    void writeFrame(String message) throws IOException;
}

final class SocketChannelConnection implements IpcConnection {
    static final int MAX_FRAME_BYTES = 256 * 1024 * 1024;

    private final SocketChannel channel;

    SocketChannelConnection(SocketChannel channel) {
        this.channel = channel;
    }

    @Override
    public boolean isOpen() {
        return channel.isOpen();
    }

    @Override
    public String readFrame() throws IOException {
        ByteBuffer lengthBuffer = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN);
        readFully(lengthBuffer);
        lengthBuffer.flip();
        int length = lengthBuffer.getInt();
        if (length < 0 || length > MAX_FRAME_BYTES) {
            throw new IOException("Codex IPC frame exceeds size limit: " + length);
        }
        ByteBuffer payload = ByteBuffer.allocate(length);
        readFully(payload);
        payload.flip();
        return StandardCharsets.UTF_8.decode(payload).toString();
    }

    @Override
    public void writeFrame(String message) throws IOException {
        byte[] payload = message.getBytes(StandardCharsets.UTF_8);
        ByteBuffer frame = ByteBuffer.allocate(4 + payload.length).order(ByteOrder.LITTLE_ENDIAN);
        frame.putInt(payload.length).put(payload);
        frame.flip();
        writeFully(frame);
    }

    private void readFully(ByteBuffer buffer) throws IOException {
        while (buffer.hasRemaining()) {
            int count = channel.read(buffer);
            if (count < 0) {
                throw new EOFException("Codex IPC connection closed");
            }
        }
    }

    private void writeFully(ByteBuffer buffer) throws IOException {
        while (buffer.hasRemaining()) {
            channel.write(buffer);
        }
    }

    @Override
    public void close() throws IOException {
        channel.close();
    }
}
