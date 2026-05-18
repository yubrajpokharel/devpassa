package com.devpassa.intellij.tool;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class JsonDiffTools {
    private JsonDiffTools() {
    }

    public record Difference(String path, String left, String right) {
    }

    public static List<Difference> diff(JsonElement left, JsonElement right, boolean ignoreArrayOrder) {
        List<Difference> differences = new ArrayList<>();
        diffInternal(differences, "$", normalize(left), normalize(right), ignoreArrayOrder);
        return differences;
    }

    private static void diffInternal(List<Difference> differences, String path, JsonElement left, JsonElement right, boolean ignoreArrayOrder) {
        if (equalsJson(left, right)) {
            return;
        }

        if (left == null) left = JsonNull.INSTANCE;
        if (right == null) right = JsonNull.INSTANCE;

        if (left.isJsonObject() && right.isJsonObject()) {
            JsonObject leftObj = left.getAsJsonObject();
            JsonObject rightObj = right.getAsJsonObject();
            Set<String> keys = new HashSet<>();
            keys.addAll(leftObj.keySet());
            keys.addAll(rightObj.keySet());

            List<String> sortedKeys = new ArrayList<>(keys);
            sortedKeys.sort(Comparator.naturalOrder());
            for (String key : sortedKeys) {
                JsonElement l = leftObj.get(key);
                JsonElement r = rightObj.get(key);
                diffInternal(differences, path + "." + key, normalize(l), normalize(r), ignoreArrayOrder);
            }
            return;
        }

        if (left.isJsonArray() && right.isJsonArray()) {
            JsonArray la = left.getAsJsonArray();
            JsonArray ra = right.getAsJsonArray();
            if (ignoreArrayOrder) {
                List<JsonElement> lSorted = sortArrayCanonical(la);
                List<JsonElement> rSorted = sortArrayCanonical(ra);
                int max = Math.max(lSorted.size(), rSorted.size());
                for (int i = 0; i < max; i++) {
                    JsonElement l = i < lSorted.size() ? lSorted.get(i) : JsonNull.INSTANCE;
                    JsonElement r = i < rSorted.size() ? rSorted.get(i) : JsonNull.INSTANCE;
                    diffInternal(differences, path + "[" + i + "]", normalize(l), normalize(r), ignoreArrayOrder);
                }
                return;
            }

            int max = Math.max(la.size(), ra.size());
            for (int i = 0; i < max; i++) {
                JsonElement l = i < la.size() ? la.get(i) : JsonNull.INSTANCE;
                JsonElement r = i < ra.size() ? ra.get(i) : JsonNull.INSTANCE;
                diffInternal(differences, path + "[" + i + "]", normalize(l), normalize(r), ignoreArrayOrder);
            }
            return;
        }

        differences.add(new Difference(path, preview(left), preview(right)));
    }

    private static JsonElement normalize(JsonElement element) {
        return element == null ? JsonNull.INSTANCE : element;
    }

    private static boolean equalsJson(JsonElement left, JsonElement right) {
        if (left == null) left = JsonNull.INSTANCE;
        if (right == null) right = JsonNull.INSTANCE;
        return left.equals(right);
    }

    private static List<JsonElement> sortArrayCanonical(JsonArray array) {
        List<JsonElement> list = new ArrayList<>();
        for (JsonElement element : array) {
            list.add(normalize(element));
        }
        list.sort(Comparator.comparing(JsonDiffTools::canonical));
        return list;
    }

    private static String canonical(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return "null";
        }

        if (element.isJsonPrimitive()) {
            JsonPrimitive primitive = element.getAsJsonPrimitive();
            if (primitive.isString()) {
                return "s:" + primitive.getAsString();
            }
            if (primitive.isBoolean()) {
                return "b:" + primitive.getAsBoolean();
            }
            if (primitive.isNumber()) {
                return "n:" + primitive.getAsNumber();
            }
            return "p:" + primitive.getAsString();
        }

        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            StringBuilder builder = new StringBuilder("a:[");
            for (int i = 0; i < array.size(); i++) {
                if (i > 0) builder.append(',');
                builder.append(canonical(array.get(i)));
            }
            builder.append(']');
            return builder.toString();
        }

        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            List<Map.Entry<String, JsonElement>> entries = new ArrayList<>(obj.entrySet());
            entries.sort(Map.Entry.comparingByKey());
            StringBuilder builder = new StringBuilder("o:{");
            for (int i = 0; i < entries.size(); i++) {
                if (i > 0) builder.append(',');
                Map.Entry<String, JsonElement> entry = entries.get(i);
                builder.append(entry.getKey()).append('=').append(canonical(entry.getValue()));
            }
            builder.append('}');
            return builder.toString();
        }

        return element.toString();
    }

    private static String preview(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return "null";
        }

        if (element.isJsonPrimitive()) {
            JsonPrimitive primitive = element.getAsJsonPrimitive();
            if (primitive.isString()) {
                return "\"" + primitive.getAsString() + "\"";
            }
            return primitive.getAsString();
        }

        if (element.isJsonArray()) {
            return "Array(" + element.getAsJsonArray().size() + ")";
        }

        if (element.isJsonObject()) {
            return "Object(" + element.getAsJsonObject().size() + ")";
        }

        return element.toString();
    }
}

