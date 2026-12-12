package su.nightexpress.sunlight.data.serialize;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.EnumSet;

public class EnumSetSerializer implements JsonSerializer<EnumSet<?>>, JsonDeserializer<EnumSet<?>> {

    @Override
    public EnumSet<?> deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
        if (json == null || json.isJsonNull() || !json.isJsonArray()) {
            return null;
        }
        if (!(typeOfT instanceof ParameterizedType parameterized)) {
            return null;
        }

        Type elementType = parameterized.getActualTypeArguments()[0];
        if (!(elementType instanceof Class<?> raw) || !raw.isEnum()) {
            return null;
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        Class<? extends Enum> enumClass = (Class<? extends Enum>) raw;
        @SuppressWarnings({"unchecked", "rawtypes"})
        EnumSet result = EnumSet.noneOf(enumClass);

        for (JsonElement element : json.getAsJsonArray()) {
            if (element == null || !element.isJsonPrimitive()) continue;
            String name = element.getAsString();
            if (name == null || name.isBlank()) continue;
            try {
                @SuppressWarnings({"unchecked", "rawtypes"})
                Enum<?> value = Enum.valueOf(enumClass, name.trim());
                result.add(value);
            }
            catch (IllegalArgumentException ignored) {
                // Skip unknown enum constants for forward/backward tolerance.
            }
        }

        return result.isEmpty() ? null : result;
    }

    @Override
    public JsonElement serialize(EnumSet<?> src, Type typeOfSrc, JsonSerializationContext context) {
        if (src == null || src.isEmpty()) {
            return JsonNull.INSTANCE;
        }
        JsonArray array = new JsonArray();
        for (Object value : src) {
            if (value instanceof Enum<?> e) {
                array.add(new JsonPrimitive(e.name()));
            }
        }
        return array;
    }
}
