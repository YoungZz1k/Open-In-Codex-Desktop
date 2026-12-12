package youngzz1k.codex.context;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Opens a Codex Desktop session without a project binding. */
final class CodexUrlLauncher {
    private static final String CODEX_NEW = "codex://new";
    private static final String CHATGPT_APP = "/Applications/ChatGPT.app";

    private CodexUrlLauncher() {
    }

    static String projectlessUrl(String prompt) {
        return CODEX_NEW + "?prompt=" + encode(prompt);
    }

    static void openProjectless(String prompt) throws Exception {
        String url = projectlessUrl(prompt);
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (osName.contains("mac")) {
            run("open", "-a", CHATGPT_APP, url);
            return;
        }
        if (osName.contains("windows")) {
            run(
                "powershell.exe",
                "-NoProfile",
                "-ExecutionPolicy",
                "Bypass",
                "-Command",
                "Start-Process '" + url.replace("'", "''") + "'"
            );
            return;
        }
        run("xdg-open", url);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static void run(String... command) throws Exception {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        if (process.waitFor() != 0) {
            throw new IOException(
                "Codex URL launch failed: " + new String(
                    process.getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8
                ).trim()
            );
        }
    }
}
