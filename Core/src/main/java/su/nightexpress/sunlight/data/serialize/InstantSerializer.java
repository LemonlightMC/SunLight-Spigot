package su.nightexpress.sunlight.data.serialize;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

import java.lang.reflect.Type;
import java.time.Instant;

public class InstantSerializer implements JsonSerializer<Instant>, JsonDeserializer<Instant> {

    @Override
    public Instant deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
        if (json == null || json.isJsonNull()) return null;

        if (json.isJsonPrimitive()) {
            JsonPrimitive primitive = json.getAsJsonPrimitive();
            if (primitive.isNumber()) {
                return Instant.ofEpochMilli(primitive.getAsLong());
            }

            String value = primitive.getAsString();
            if (value == null || value.isBlank()) return null;

            try {
                return Instant.ofEpochMilli(Long.parseLong(value));
            }
            catch (NumberFormatException ignored) {
                return Instant.parse(value);
            }
        }

        if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            if (object.has("seconds")) {
                long seconds = object.get("seconds").getAsLong();
                long nanos = object.has("nanos") ? object.get("nanos").getAsLong() : 0L;
                return Instant.ofEpochSecond(seconds, nanos);
            }
        }

        throw new JsonParseException("Cannot parse Instant from: " + json);
    }

    @Override
    public JsonElement serialize(Instant src, Type typeOfSrc, JsonSerializationContext context) {
        if (src == null) return JsonNull.INSTANCE;
        return new JsonPrimitive(src.toEpochMilli());
    }
}
