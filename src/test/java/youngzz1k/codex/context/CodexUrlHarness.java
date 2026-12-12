package youngzz1k.codex.context;

public final class CodexUrlHarness {
    private CodexUrlHarness() {
    }

    public static void main(String[] args) {
        String url = CodexUrlLauncher.projectlessUrl("File: /tmp/My File.java\nLine: 12-20");
        require(url.startsWith("codex://new?prompt="), "projectless scheme");
        require(!url.contains("path="), "must not send project path");
        require(url.contains("%20"), "space encoding");
        require(url.contains("%0A"), "line encoding");
        require(!url.contains("+"), "plus encoding");
        System.out.println("PASS projectless url");
    }

    private static void require(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
