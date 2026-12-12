package youngzz1k.codex.context;

import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.ActionUpdateThreadAware;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

/**
 * Opens a projectless Codex session with the current file prompt. No project
 * path is sent; the prompt carries only the file path and line range.
 */
public final class CopyCodexReferenceAction extends AnAction implements ActionUpdateThreadAware {
    private static final Logger LOG = Logger.getInstance(CopyCodexReferenceAction.class);

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void update(@NotNull AnActionEvent event) {
        Project project = event.getProject();
        event.getPresentation().setEnabledAndVisible(project != null);
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent event) {
        Project project = event.getProject();
        if (project == null) {
            return;
        }
        try {
            EditorContext.ActiveFile activeFile = EditorContext.captureActiveFileForAction(project);
            String prompt = CodexFilePrompt.from(activeFile);
            String reference = CodexReference.from(activeFile);
            if (prompt == null || reference == null) {
                notify(project, "Open an editable file first.", NotificationType.WARNING);
                return;
            }

            // Keep a clipboard fallback and open Codex through the projectless
            // codex://new URL. No project path is passed.
            CopyPasteManager.copyTextToClipboard(reference);
            CodexUrlLauncher.openProjectless(prompt);
        } catch (Exception error) {
            LOG.warn("Could not open a projectless Codex session", error);
            notify(project, "Could not open Codex: " + error.getMessage(), NotificationType.ERROR);
        }
    }

    private static void notify(Project project, String content, NotificationType type) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup("Open In Codex Desktop")
            .createNotification(content, type)
            .notify(project);
    }
}
