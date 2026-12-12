package youngzz1k.codex.context;

import com.intellij.openapi.application.Application;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.editor.Caret;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class EditorContext {
    private static final int MAX_SELECTION_CHARS = 40_000;

    private EditorContext() {
    }

    static Snapshot capture(Project project) throws Exception {
        Application application = ApplicationManager.getApplication();

        if (application.isDispatchThread()) {
            // Do not enqueue work on EDT and synchronously wait for that same
            // thread; status-bar callbacks can also arrive on EDT.
            return ReadAction.compute(() -> captureOnEdt(project));
        }

        CompletableFuture<Snapshot> result = new CompletableFuture<>();
        application.invokeLater(
            () -> {
                try {
                    result.complete(ReadAction.compute(() -> captureOnEdt(project)));
                } catch (Throwable error) {
                    result.completeExceptionally(error);
                }
            },
            ModalityState.any()
        );
        try {
            return result.get(5, TimeUnit.SECONDS);
        } catch (TimeoutException error) {
            throw new IllegalStateException("Timed out while collecting editor context", error);
        } catch (ExecutionException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            throw new IllegalStateException("Could not collect editor context", cause);
        }
    }

    static ActiveFile captureActiveFileForAction(Project project) {
        Application application = ApplicationManager.getApplication();
        if (application.isDispatchThread()) {
            return ReadAction.compute(() -> activeFileOnEdt(project));
        }
        CompletableFuture<ActiveFile> result = new CompletableFuture<>();
        application.invokeLater(
            () -> {
                try {
                    result.complete(ReadAction.compute(() -> activeFileOnEdt(project)));
                } catch (Throwable error) {
                    result.completeExceptionally(error);
                }
            },
            ModalityState.any()
        );
        try {
            return result.get(5, TimeUnit.SECONDS);
        } catch (Exception error) {
            throw new IllegalStateException("Could not collect the active file", error);
        }
    }

    private static ActiveFile activeFileOnEdt(Project project) {
        FileEditorManager editorManager = FileEditorManager.getInstance(project);
        Editor editor = editorManager.getSelectedTextEditor();
        if (editor == null) {
            return null;
        }
        VirtualFile file = FileDocumentManager.getInstance().getFile(editor.getDocument());
        return file == null ? null : activeFile(project, editor, file);
    }

    private static Snapshot captureOnEdt(Project project) {
        FileEditorManager editorManager = FileEditorManager.getInstance(project);
        Editor editor = editorManager.getSelectedTextEditor();
        ActiveFile activeFile = null;
        if (editor != null) {
            VirtualFile file = FileDocumentManager.getInstance().getFile(editor.getDocument());
            if (file != null) {
                activeFile = activeFile(project, editor, file);
            }
        }

        List<FileDescriptor> openTabs = new ArrayList<>();
        for (VirtualFile file : editorManager.getOpenFiles()) {
            FileDescriptor descriptor = descriptor(project, file);
            if (openTabs.stream().noneMatch(tab -> tab.path.equals(descriptor.path))) {
                openTabs.add(descriptor);
            }
        }
        return new Snapshot(activeFile, openTabs);
    }

    private static ActiveFile activeFile(Project project, Editor editor, VirtualFile file) {
        Document document = editor.getDocument();
        Caret primaryCaret = editor.getCaretModel().getPrimaryCaret();
        Range primaryRange = range(document, primaryCaret.getSelectionStart(), primaryCaret.getSelectionEnd());

        List<Range> selections = new ArrayList<>();
        int selectedCharacters = 0;
        for (Caret caret : editor.getCaretModel().getAllCarets()) {
            if (!caret.hasSelection()) {
                continue;
            }
            int start = Math.min(caret.getSelectionStart(), caret.getSelectionEnd());
            int end = Math.max(caret.getSelectionStart(), caret.getSelectionEnd());
            selections.add(range(document, start, end));
            selectedCharacters += end - start;
        }

        String selectedText = "";
        if (selections.size() <= 1 && primaryCaret.hasSelection()) {
            selectedText = selectedText(
                document.getCharsSequence(),
                primaryCaret.getSelectionStart(),
                primaryCaret.getSelectionEnd()
            );
        }

        FileDescriptor descriptor = descriptor(project, file);
        PsiFile psiFile = PsiDocumentManager.getInstance(project).getPsiFile(document);
        String language = psiFile == null ? null : psiFile.getLanguage().getDisplayName();
        return new ActiveFile(
            descriptor.label,
            descriptor.path,
            descriptor.fsPath,
            language,
            primaryRange,
            selectedText,
            selections,
            selectedCharacters
        );
    }

    private static Range range(Document document, int startOffset, int endOffset) {
        return new Range(position(document, startOffset), position(document, endOffset));
    }

    private static Position position(Document document, int rawOffset) {
        int offset = Math.max(0, Math.min(rawOffset, document.getTextLength()));
        if (document.getLineCount() == 0) {
            return new Position(0, 0);
        }
        int line = document.getLineNumber(offset);
        return new Position(line, offset - document.getLineStartOffset(line));
    }

    private static String selectedText(CharSequence chars, int rawStart, int rawEnd) {
        int start = Math.max(0, Math.min(Math.min(rawStart, rawEnd), chars.length()));
        int end = Math.max(0, Math.min(Math.max(rawStart, rawEnd), chars.length()));
        if (end - start <= MAX_SELECTION_CHARS) {
            return chars.subSequence(start, end).toString();
        }
        return chars.subSequence(start, start + MAX_SELECTION_CHARS)
            + "\n[Selection truncated by Open In Codex Desktop to " + MAX_SELECTION_CHARS + " characters.]";
    }

    private static FileDescriptor descriptor(Project project, VirtualFile file) {
        String fsPath = file.getPath();
        String basePath = project.getBasePath();
        String relativePath = fsPath;
        if (basePath != null) {
            Path base = Path.of(basePath).toAbsolutePath().normalize();
            Path absolute = Path.of(fsPath).toAbsolutePath().normalize();
            if (absolute.startsWith(base)) {
                relativePath = base.relativize(absolute).toString().replace('\\', '/');
            }
        }
        return new FileDescriptor(file.getName(), relativePath, fsPath);
    }

    record Snapshot(ActiveFile activeFile, List<FileDescriptor> openTabs) {
        Map<String, Object> toJson() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("activeFile", activeFile == null ? null : activeFile.toJson());
            value.put("openTabs", openTabs.stream().map(FileDescriptor::toJson).toList());
            value.put("processEnv", Map.of());
            return value;
        }
    }

    record ActiveFile(
        String label,
        String path,
        String fsPath,
        String language,
        Range selection,
        String activeSelectionContent,
        List<Range> selections,
        int selectionCharacterCount
    ) {
        Map<String, Object> toJson() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("label", label);
            value.put("path", path);
            value.put("fsPath", fsPath);
            value.put("language", language);
            value.put("selection", selection.toJson());
            value.put("activeSelectionContent", activeSelectionContent);
            value.put("selections", selections.stream().map(Range::toJson).toList());
            return value;
        }
    }

    record FileDescriptor(String label, String path, String fsPath) {
        Map<String, Object> toJson() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("label", label);
            value.put("path", path);
            value.put("fsPath", fsPath);
            return value;
        }
    }

    record Range(Position start, Position end) {
        String displayLines() {
            int startLine = start.line + 1;
            int endLine = end.line + 1;
            return startLine == endLine ? Integer.toString(startLine) : startLine + "-" + endLine;
        }

        Map<String, Object> toJson() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("start", start.toJson());
            value.put("end", end.toJson());
            return value;
        }
    }

    record Position(int line, int character) {
        Map<String, Object> toJson() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("line", line);
            value.put("character", character);
            return value;
        }
    }
}
