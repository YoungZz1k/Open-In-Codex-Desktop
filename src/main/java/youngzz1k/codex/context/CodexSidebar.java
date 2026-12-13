package youngzz1k.codex.context;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** 文件路径和行号作为独立参数传递，不拼接到脚本代码中。 */
final class CodexSidebar {
    private CodexSidebar() {}

    static void open(Path file, int line) throws IOException, InterruptedException {
        if (!Files.isRegularFile(file) || !Files.isReadable(file)) {
            throw new IOException("当前文件无法读取，请确认文件已保存到本机。");
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        boolean mac = os.startsWith("mac");
        ProcessBuilder builder;
        if (mac) {
            builder = new ProcessBuilder("/usr/bin/osascript", "-l", "JavaScript", "-",
                file.toString(), Integer.toString(line));
        } else if (os.startsWith("windows")) {
            String shell = Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell",
                "v1.0", "powershell.exe").toString();
            // 对脚本进行编码，避免 Windows 命令行在传递时破坏非 ASCII 界面文本和引号。
            String script = Base64.getEncoder().encodeToString(
                script("windows.ps1").getBytes(StandardCharsets.UTF_16LE));
            builder = new ProcessBuilder(shell, "-NoProfile", "-NonInteractive", "-STA",
                "-EncodedCommand", script);
            builder.environment().put("IDEA_CODEX_FILE", file.toString());
            builder.environment().put("IDEA_CODEX_LINE", Integer.toString(line));
        } else {
            throw new IOException("当前版本支持 macOS 和 Windows。");
        }

        Process process = builder.redirectErrorStream(true).start();
        try {
            try (var input = process.getOutputStream()) {
                if (mac) input.write(script("macos.js").getBytes(StandardCharsets.UTF_8));
            }
            if (!process.waitFor(24, TimeUnit.SECONDS)) {
                throw new IOException("Codex 跳转超时，请检查桌面端和辅助功能权限。");
            }
            String result = new String(process.getInputStream().readNBytes(2048), StandardCharsets.UTF_8).trim();
            if (process.exitValue() != 0 || !result.equals("OK")) {
                throw new IOException(switch (result) {
                    case "ACCESS" -> "请在系统设置 → 隐私与安全性 → 辅助功能中允许 IntelliJ IDEA 操作 Codex。";
                    case "APP" -> "无法激活 Codex，请先打开桌面端并进入本地项目会话。";
                    case "LAUNCH" -> "macOS 无法打开 Codex，请检查桌面端是否已安装。";
                    case "ACTIVATE" -> "Codex 未切到前台，请检查是否有系统弹窗或其他窗口占用焦点。";
                    case "WINDOW" -> "Codex 已在前台，但未找到可用窗口。请打开本地项目会话后重试。";
                    case "FOCUS" -> "Codex 已失去焦点，跳转已停止。";
                    case "SEARCH" -> "未识别文件搜索框，请检查 Codex 本地会话和默认文件搜索快捷键。";
                    case "FILE" -> "Codex 没有找到该路径，请检查当前工作区、搜索范围和文件访问权限。";
                    case "LINE" -> "未能确认行号跳转。请在 Codex 切换到源码编辑视图，按 "
                        + (mac ? "⌘L" : "Ctrl+L") + " 定位到第 " + line + " 行。";
                    default -> "无法控制 Codex，请检查系统自动化权限和桌面端版本。";
                });
            }
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    private static String script(String name) throws IOException {
        try (var stream = CodexSidebar.class.getResourceAsStream("/desktop/" + name)) {
            if (stream == null) throw new IOException("插件资源缺失，请重新安装。");
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
