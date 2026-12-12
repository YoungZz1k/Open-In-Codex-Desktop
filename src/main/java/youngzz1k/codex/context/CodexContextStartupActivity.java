package youngzz1k.codex.context;

import com.intellij.openapi.components.ServiceManager;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.startup.ProjectActivity;
import kotlin.Unit;
import kotlin.coroutines.Continuation;

public final class CodexContextStartupActivity implements ProjectActivity, DumbAware {
    @Override
    public Object execute(Project project, Continuation<? super Unit> continuation) {
        ServiceManager.getService(project, CodexContextService.class);
        return Unit.INSTANCE;
    }
}
