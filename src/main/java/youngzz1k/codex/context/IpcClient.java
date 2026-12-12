package youngzz1k.codex.context;

import com.google.gson.JsonObject;

import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

final class IpcClient implements java.io.Closeable {
    private final IpcConnection connection;
    private final String clientId;

    private IpcClient(IpcConnection connection, String clientId) {
        this.connection = connection;
        this.clientId = clientId;
    }

    static IpcClient connect(Path socketPath, long timeoutMillis) throws IOException {
        SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
        try {
            channel.configureBlocking(false);
            try (Selector selector = Selector.open()) {
                long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
                SelectionKey key = channel.register(selector, 0);
                boolean connected = channel.connect(UnixDomainSocketAddress.of(socketPath));
                if (!connected) {
                    await(selector, key, SelectionKey.OP_CONNECT, deadline);
                    if (!channel.finishConnect()) {
                        throw new IOException("Could not finish Codex IPC connection");
                    }
                }
                String requestId = UUID.randomUUID().toString();
                JsonObject initialize = new JsonObject();
                initialize.addProperty("type", "request");
                initialize.addProperty("requestId", requestId);
                initialize.addProperty("sourceClientId", "initializing-client");
                initialize.addProperty("version", 0);
                initialize.addProperty("method", "initialize");
                JsonObject params = new JsonObject();
                params.addProperty("clientType", "jetbrains-ide-context");
                initialize.add("params", params);
                writeFrame(channel, selector, key, initialize.toString(), deadline);

                while (true) {
                    JsonObject response = Json.parseObject(readFrame(channel, selector, key, deadline));
                    if (!"response".equals(Json.string(response, "type"))
                        || !requestId.equals(Json.string(response, "requestId"))) {
                        continue;
                    }
                    if (!"success".equals(Json.string(response, "resultType"))) {
                        throw new IOException("Codex IPC initialize failed: " + Json.string(response, "error"));
                    }
                    JsonObject result = Json.object(response, "result");
                    String clientId = result == null ? null : Json.string(result, "clientId");
                    if (clientId == null || clientId.isBlank()) {
                        throw new IOException("Codex IPC initialize returned no client ID");
                    }
                    key.cancel();
                    selector.selectNow();
                    channel.configureBlocking(true);
                    return new IpcClient(new SocketChannelConnection(channel), clientId);
                }
            }
        } catch (Throwable error) {
            try {
                channel.close();
            } catch (IOException ignored) {
            }
            if (error instanceof IOException io) {
                throw io;
            }
            throw new IOException("Could not initialize Codex IPC", error);
        }
    }

    IpcConnection connection() {
        return connection;
    }

    String clientId() {
        return clientId;
    }

    @Override
    public void close() throws IOException {
        connection.close();
    }

    private static void writeFrame(
        SocketChannel channel,
        Selector selector,
        SelectionKey key,
        String message,
        long deadline
    ) throws IOException {
        byte[] payload = message.getBytes(StandardCharsets.UTF_8);
        ByteBuffer frame = ByteBuffer.allocate(4 + payload.length)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(payload.length)
            .put(payload);
        frame.flip();
        while (frame.hasRemaining()) {
            int written = channel.write(frame);
            if (written == 0) {
                await(selector, key, SelectionKey.OP_WRITE, deadline);
            }
        }
    }

    private static String readFrame(
        SocketChannel channel,
        Selector selector,
        SelectionKey key,
        long deadline
    ) throws IOException {
        ByteBuffer lengthBuffer = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN);
        readFully(channel, selector, key, lengthBuffer, deadline);
        lengthBuffer.flip();
        int length = lengthBuffer.getInt();
        if (length < 0 || length > SocketChannelConnection.MAX_FRAME_BYTES) {
            throw new IOException("Invalid Codex IPC frame length: " + length);
        }
        ByteBuffer payload = ByteBuffer.allocate(length);
        readFully(channel, selector, key, payload, deadline);
        payload.flip();
        return StandardCharsets.UTF_8.decode(payload).toString();
    }

    private static void readFully(
        SocketChannel channel,
        Selector selector,
        SelectionKey key,
        ByteBuffer buffer,
        long deadline
    ) throws IOException {
        while (buffer.hasRemaining()) {
            int count = channel.read(buffer);
            if (count < 0) {
                throw new java.io.EOFException("Codex IPC connection closed");
            }
            if (count == 0) {
                await(selector, key, SelectionKey.OP_READ, deadline);
            }
        }
    }

    private static void await(Selector selector, SelectionKey key, int operation, long deadline)
        throws IOException {
        while (true) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0L) {
                throw new IOException("Timed out waiting for Codex IPC");
            }
            key.interestOps(operation);
            int selected = selector.select(Math.max(1L, TimeUnit.NANOSECONDS.toMillis(remaining)));
            boolean ready = selector.selectedKeys().stream()
                .anyMatch(selectedKey -> selectedKey == key && (selectedKey.readyOps() & operation) != 0);
            selector.selectedKeys().clear();
            key.interestOps(0);
            if (selected > 0 && ready) {
                return;
            }
        }
    }
}
