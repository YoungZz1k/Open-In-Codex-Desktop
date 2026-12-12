package youngzz1k.codex.context;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.Map;

final class Json {
    private static final Gson GSON = new Gson();

    private Json() {
    }

    static String write(Object value) {
        return GSON.toJson(value);
    }

    static JsonObject parseObject(String value) {
        JsonElement element = JsonParser.parseString(value);
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("Expected a JSON object");
        }
        return element.getAsJsonObject();
    }

    static JsonObject object(Map<String, ?> value) {
        JsonElement element = GSON.toJsonTree(value);
        return element.getAsJsonObject();
    }

    static String string(JsonObject object, String name) {
        JsonElement value = object.get(name);
        if (value == null || value.isJsonNull() || !value.isJsonPrimitive()) {
            return null;
        }
        return value.getAsString();
    }

    static JsonObject object(JsonObject object, String name) {
        JsonElement value = object.get(name);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
    }
}
