package youngzz1k.codex.context;

import com.google.gson.JsonObject;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

public final class IpcClientHarness {
    private IpcClientHarness() {
    }

    public static void main(String[] args) throws Exception {
        Path socket = Path.of(args[0]);
        Files.deleteIfExists(socket);
        CompletableFuture<Void> initialized = new CompletableFuture<>();
        Thread serverThread = new Thread(() -> {
            try (ServerSocketChannel server = ServerSocketChannel.open(StandardProtocolFamily.UNIX)) {
                server.bind(UnixDomainSocketAddress.of(socket));
                while (!initialized.isDone()) {
                    try (SocketChannel channel = server.accept();
                         SocketChannelConnection connection = new SocketChannelConnection(channel)) {
                        if (!initialized.isDone()) {
                            try {
                                JsonObject initialize = Json.parseObject(connection.readFrame());
                                require("initialize".equals(Json.string(initialize, "method")), "initialize");
                                JsonObject response = new JsonObject();
                                response.addProperty("type", "response");
                                response.add("requestId", initialize.get("requestId"));
                                response.addProperty("resultType", "success");
                                JsonObject result = new JsonObject();
                                result.addProperty("clientId", "test-client");
                                response.add("result", result);
                                connection.writeFrame(response.toString());
                                initialized.complete(null);
                            } catch (Exception probeClosed) {
                                // A readiness probe may connect and close without a frame.
                            }
                        }
                    }
                }
            } catch (Throwable error) {
                initialized.completeExceptionally(error);
            }
        }, "fake-codex-router");
        serverThread.setDaemon(true);
        serverThread.start();

        long deadline = System.currentTimeMillis() + 3_000;
        while (!canConnect(socket) && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        try (IpcClient client = IpcClient.connect(socket, 2_000)) {
            initialized.get();
            require("test-client".equals(client.clientId()), "client id");
            System.out.println("PASS ipc initialize");
        } finally {
            Files.deleteIfExists(socket);
        }
    }

    private static boolean canConnect(Path socket) {
        if (!Files.exists(socket)) {
            return false;
        }
        try (SocketChannel ignored = SocketChannel.open(StandardProtocolFamily.UNIX)) {
            ignored.connect(UnixDomainSocketAddress.of(socket));
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void require(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
