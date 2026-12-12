package youngzz1k.codex.context;

import com.google.gson.JsonObject;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Project-scoped Codex IDE context provider. */
@Service(Service.Level.PROJECT)
public final class CodexContextService implements Disposable {
    private static final Logger LOG = Logger.getInstance(CodexContextService.class);
    private static final long CONNECT_TIMEOUT_MILLIS = 5_000L;
    private static final long RETRY_MILLIS = 1_000L;

    private final Project project;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Open In Codex Desktop");
        thread.setDaemon(true);
        return thread;
    });
    private final Object bridgeLock = new Object();
    private final ContextHandler contextHandler;

    private volatile IpcConnection connection;
    private volatile boolean disposed;

    public CodexContextService(Project project) {
        this.project = project;
        this.contextHandler = new ContextHandler(this::workspaceMatches, () -> EditorContext.capture(project));
        executor.execute(this::bridgeLoop);
    }

    private boolean isConnected() {
        synchronized (bridgeLock) {
            IpcConnection current = connection;
            return current != null && current.isOpen();
        }
    }

    private void bridgeLoop() {
        while (!disposed) {
            try {
                if (!isConnected()) {
                    connectToAvailableRouter();
                }
                sleep(RETRY_MILLIS);
            } catch (Throwable error) {
                if (!disposed) {
                    LOG.debug("Open In Codex Desktop is waiting for Codex IPC", error);
                }
                disconnectClient();
                sleep(RETRY_MILLIS);
            }
        }
    }

    private void connectToAvailableRouter() throws IOException {
        Path codexHomeSocket = codexHomeIpcSocketPath();
        Path nativeSocket = systemTempIpcSocketPath();

        Path target = Files.exists(codexHomeSocket) ? codexHomeSocket
            : Files.exists(nativeSocket) ? nativeSocket
            : null;

        if (target == null) {
            return;
        }

        IpcClient candidate = IpcClient.connect(target, CONNECT_TIMEOUT_MILLIS);
        synchronized (bridgeLock) {
            if (disposed) {
                candidate.close();
                return;
            }
            connection = candidate.connection();
            LOG.info("Open In Codex Desktop registered as " + candidate.clientId() + " via " + target);
        }
        serve(candidate.connection());
    }

    private void serve(IpcConnection current) {
        try {
            while (!disposed && current.isOpen()) {
                JsonObject message = Json.parseObject(current.readFrame());
                switch (Json.string(message, "type")) {
                    case "client-discovery-request" ->
                        current.writeFrame(discoveryResponse(message).toString());
                    case "request" ->
                        current.writeFrame(requestResponse(message).toString());
                    default -> {
                    }
                }
            }
        } catch (IOException error) {
            if (!disposed) {
                LOG.debug("Codex router disconnected", error);
            }
        } finally {
            synchronized (bridgeLock) {
                if (connection == current) {
                    connection = null;
                }
            }
            try {
                current.close();
            } catch (IOException ignored) {
            }
        }
    }

    private JsonObject requestResponse(JsonObject message) {
        return contextHandler.request(message);
    }

    private JsonObject discoveryResponse(JsonObject message) {
        return contextHandler.discovery(message);
    }

    private boolean workspaceMatches(String workspaceRoot) {
        String basePath = project.getBasePath();
        if (basePath == null || project.isDisposed()) {
            return false;
        }
        if (workspaceRoot == null || workspaceRoot.isBlank()) {
            return true;
        }
        String root = normalize(workspaceRoot);
        String base = normalize(basePath);
        return root.equals(base) || root.startsWith(base + "/") || base.startsWith(root + "/");
    }

    private Path codexHomeIpcSocketPath() {
        String configured = System.getenv("CODEX_HOME");
        Path home = configured == null || configured.isBlank()
            ? Paths.get(System.getProperty("user.home"), ".codex")
            : Paths.get(configured);
        return home.resolve("ipc").resolve("ipc.sock");
    }

    private Path systemTempIpcSocketPath() {
        String configured = System.getenv("TMPDIR");
        Path temp = configured == null || configured.isBlank()
            ? Paths.get(System.getProperty("java.io.tmpdir"))
            : Paths.get(configured);
        return temp.resolve("codex-ipc").resolve("ipc-" + uid() + ".sock");
    }

    private long uid() {
        try {
            Object unixSystem = Class.forName("com.sun.security.auth.module.UnixSystem")
                .getDeclaredConstructor().newInstance();
            return (Long) unixSystem.getClass().getMethod("getUid").invoke(unixSystem);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private String normalize(String path) {
        return Paths.get(path).toAbsolutePath().normalize().toString().replace('\\', '/');
    }

    private void disconnectClient() {
        synchronized (bridgeLock) {
            IpcConnection current = connection;
            connection = null;
            if (current != null) {
                try {
                    current.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private void sleep(long millis) {
        if (disposed) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void dispose() {
        disposed = true;
        disconnectClient();
        executor.shutdownNow();
    }
}
