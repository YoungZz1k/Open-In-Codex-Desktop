package youngzz1k.codex.context;

import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.util.SystemInfo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Activates the current Codex Desktop app after copying a file reference. */
final class CodexDesktopPaster {
    private static final String CODEX_APP = "/Applications/ChatGPT.app";

    private CodexDesktopPaster() {
    }

    static void copyAndActivateCodex(String reference) throws Exception {
        if (!SystemInfo.isMac) {
            throw new IllegalStateException("Activating Codex Desktop is only supported on macOS.");
        }

        CopyPasteManager.copyTextToClipboard(reference);

        Process open = new ProcessBuilder("open", "-a", CODEX_APP)
            .redirectErrorStream(true)
            .start();
        if (open.waitFor() != 0) {
            throw new IllegalStateException("Could not activate ChatGPT.app: " + read(open));
        }
    }

    private static String read(Process process) throws IOException {
        return new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
    }
}
