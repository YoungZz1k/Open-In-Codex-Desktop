package youngzz1k.codex.context;

final class CodexFilePrompt {
    private CodexFilePrompt() {
    }

    static String from(EditorContext.ActiveFile activeFile) {
        if (activeFile == null) {
            return null;
        }
        return "File: " + activeFile.fsPath() + "\nLine: " + lineRange(activeFile);
    }

    private static String lineRange(EditorContext.ActiveFile activeFile) {
        EditorContext.Range primary = activeFile.selection();
        int start = primary.start().line() + 1;
        int end = primary.end().line() + 1;
        return start == end ? Integer.toString(start) : start + "-" + end;
    }
}
