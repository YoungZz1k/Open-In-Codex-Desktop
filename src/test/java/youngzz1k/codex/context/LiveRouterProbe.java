package youngzz1k.codex.context;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class LiveRouterProbe {
    private LiveRouterProbe() {
    }

    public static void main(String[] args) throws Exception {
        Path socket = Paths.get(System.getProperty("user.home"), ".codex", "ipc", "ipc.sock");
        if (!Files.exists(socket)) {
            System.out.println("SKIP no Codex IPC router at " + socket);
            return;
        }
        try (IpcClient client = IpcClient.connect(socket, 3_000)) {
            System.out.println("PASS connected clientId=" + client.clientId());
        }
    }
}
