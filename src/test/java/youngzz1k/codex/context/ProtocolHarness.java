package youngzz1k.codex.context;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;

public final class ProtocolHarness {
    private ProtocolHarness() {
    }

    public static void main(String[] args) {
        EditorContext.Range range = new EditorContext.Range(
            new EditorContext.Position(4, 2),
            new EditorContext.Position(6, 0)
        );
        EditorContext.ActiveFile activeFile = new EditorContext.ActiveFile(
            "Demo.java",
            "src/Demo.java",
            "/tmp/demo-project/src/Demo.java",
            "Java",
            range,
            "selected code",
            List.of(range),
            "selected code".length()
        );
        EditorContext.Snapshot snapshot = new EditorContext.Snapshot(
            activeFile,
            List.of(new EditorContext.FileDescriptor(
                "Demo.java",
                "src/Demo.java",
                "/tmp/demo-project/src/Demo.java"
            ))
        );
        ContextHandler handler = new ContextHandler(
            root -> root != null && root.startsWith("/tmp/demo-project"),
            () -> snapshot
        );

        JsonObject request = new JsonObject();
        request.addProperty("type", "request");
        request.addProperty("requestId", "context-1");
        request.addProperty("method", "ide-context");
        JsonObject params = new JsonObject();
        params.addProperty("workspaceRoot", "/tmp/demo-project");
        request.add("params", params);

        JsonObject response = handler.request(request);
        require("success".equals(Json.string(response, "resultType")), "response success");
        JsonObject context = response.getAsJsonObject("result").getAsJsonObject("ideContext");
        JsonObject sentFile = context.getAsJsonObject("activeFile");
        require(sentFile != null, "activeFile present");
        require("src/Demo.java".equals(Json.string(sentFile, "path")), "relative path");
        require("selected code".equals(
            Json.string(sentFile, "activeSelectionContent")
        ), "selection content");
        require(context.getAsJsonArray("openTabs").size() == 1, "open tabs");
        require(response.getAsJsonObject("result").has("type"), "result envelope");
        System.out.println("PASS " + Json.string(response, "resultType"));
    }

    private static void require(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
