package youngzz1k.codex.context;

import java.util.List;

public final class ActionReferenceHarness {
    private ActionReferenceHarness() {
    }

    public static void main(String[] args) {
        EditorContext.Position line = new EditorContext.Position(41, 0);
        EditorContext.Range range = new EditorContext.Range(line, line);
        EditorContext.ActiveFile active = new EditorContext.ActiveFile(
            "Demo.java", "Demo.java", "/tmp/Demo.java", "Java", range, "", List.of(), 0
        );
        String reference = CodexReference.from(active);
        require("@/tmp/Demo.java#L42".equals(reference), "line reference");
        System.out.println("PASS action reference");
    }

    private static void require(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
