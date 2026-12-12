package youngzz1k.codex.context;

import com.google.gson.JsonObject;

import java.io.IOException;

/** Pure protocol logic, deliberately independent of IntelliJ's Project object. */
final class ContextHandler {
    interface WorkspaceMatcher {
        boolean matches(String workspaceRoot);
    }

    interface ContextCapture {
        EditorContext.Snapshot capture() throws Exception;
    }

    private final WorkspaceMatcher workspaceMatcher;
    private final ContextCapture contextCapture;

    ContextHandler(WorkspaceMatcher workspaceMatcher, ContextCapture contextCapture) {
        this.workspaceMatcher = workspaceMatcher;
        this.contextCapture = contextCapture;
    }

    JsonObject request(JsonObject request) {
        String requestId = Json.string(request, "requestId");
        if (!"ide-context".equals(Json.string(request, "method"))) {
            return error(requestId, "no-handler-for-request");
        }
        if (!workspaceMatcher.matches(workspaceRoot(request))) {
            return error(requestId, "no-client-found");
        }
        EditorContext.Snapshot snapshot;
        try {
            snapshot = contextCapture.capture();
        } catch (Exception error) {
            return error(requestId, "context-unavailable");
        }
        JsonObject response = new JsonObject();
        response.addProperty("type", "response");
        response.add("requestId", request.get("requestId"));
        response.addProperty("resultType", "success");
        response.addProperty("method", "ide-context");
        response.addProperty("handledByClientId", "fake-client");
        JsonObject result = new JsonObject();
        result.addProperty("type", "broadcast");
        result.add("ideContext", Json.object(snapshot.toJson()));
        response.add("result", result);
        return response;
    }

    JsonObject discovery(JsonObject discovery) {
        JsonObject request = Json.object(discovery, "request");
        boolean canHandle = request != null
            && "ide-context".equals(Json.string(request, "method"))
            && workspaceMatcher.matches(workspaceRoot(request));
        JsonObject response = new JsonObject();
        response.addProperty("type", "client-discovery-response");
        response.add("requestId", discovery.get("requestId"));
        JsonObject body = new JsonObject();
        body.addProperty("canHandle", canHandle);
        response.add("response", body);
        return response;
    }

    static String workspaceRoot(JsonObject message) {
        JsonObject params = Json.object(message, "params");
        return params == null ? null : Json.string(params, "workspaceRoot");
    }

    static JsonObject error(String requestId, String message) {
        JsonObject response = new JsonObject();
        response.addProperty("type", "response");
        response.addProperty("requestId", requestId);
        response.addProperty("resultType", "error");
        response.addProperty("error", message);
        return response;
    }
}
