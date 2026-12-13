package youngzz1k.codex.context;

import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.startup.ProjectActivity;
import com.intellij.openapi.util.SystemInfo;
import kotlin.Unit;
import kotlin.coroutines.Continuation;

public final class CodexContextStartupActivity implements ProjectActivity, DumbAware {
    @Override
    public Object execute(Project project, Continuation<? super Unit> continuation) {
        if (SystemInfo.isUnix) {
            project.getService(CodexContextService.class);
        }
        return Unit.INSTANCE;
    }
}
