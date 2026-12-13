package youngzz1k.codex.context;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** 用于生成旧版 URL。侧栏跳转不会新建会话。 */
final class CodexUrlLauncher {
    private static final String CODEX_NEW = "codex://new";

    private CodexUrlLauncher() {
    }

    static String projectlessUrl(String prompt) {
        return CODEX_NEW + "?prompt=" + encode(prompt);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
