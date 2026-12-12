package youngzz1k.codex.context;

import java.util.List;

public final class CodexReferenceHarness {
    private CodexReferenceHarness() {
    }

    public static void main(String[] args) {
        EditorContext.Position caret = new EditorContext.Position(9, 0);
        EditorContext.Position end = new EditorContext.Position(11, 4);
        EditorContext.ActiveFile noSelection = file(new EditorContext.Range(caret, caret), List.of());
        require("@/tmp/Demo.java#L10".equals(CodexReference.from(noSelection)), "caret line");

        EditorContext.Range selectedRange = new EditorContext.Range(caret, end);
        EditorContext.ActiveFile selected = file(selectedRange, List.of(selectedRange));
        require("@/tmp/Demo.java#L10-L12".equals(CodexReference.from(selected)), "selection range");
        System.out.println("PASS codex reference");
    }

    private static EditorContext.ActiveFile file(EditorContext.Range range, List<EditorContext.Range> selections) {
        return new EditorContext.ActiveFile(
            "Demo.java",
            "Demo.java",
            "/tmp/Demo.java",
            "Java",
            range,
            "",
            selections,
            0
        );
    }

    private static void require(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
