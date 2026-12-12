package youngzz1k.codex.context;

final class CodexReference {
    private CodexReference() {
    }

    static String from(EditorContext.ActiveFile activeFile) {
        if (activeFile == null) {
            return null;
        }
        String reference = "@" + activeFile.fsPath();
        EditorContext.Range primary = activeFile.selection();
        int startLine = primary.start().line() + 1;
        int endLine = primary.end().line() + 1;
        if (startLine == endLine) {
            return reference + "#L" + startLine;
        }
        return reference + "#L" + startLine + "-L" + endLine;
    }
}
