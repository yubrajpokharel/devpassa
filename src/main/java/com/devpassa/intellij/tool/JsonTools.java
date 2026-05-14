package com.devpassa.intellij.tool;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

public final class JsonTools {
    private static final Gson PRETTY_GSON = new GsonBuilder()
            .disableHtmlEscaping()
            .setPrettyPrinting()
            .create();
    private static final Gson COMPACT_GSON = new GsonBuilder()
            .disableHtmlEscaping()
            .create();

    private JsonTools() {
    }

    public static String format(String input) {
        return PRETTY_GSON.toJson(parse(input));
    }

    public static String minify(String input) {
        return COMPACT_GSON.toJson(parse(input));
    }

    public static String escape(String input) {
        return COMPACT_GSON.toJson(input);
    }

    public static String unescape(String input) {
        String trimmed = input.trim();

        try {
            JsonElement parsed = JsonParser.parseString(trimmed);

            if (parsed.isJsonPrimitive() && parsed.getAsJsonPrimitive().isString()) {
                return parsed.getAsString();
            }

            return PRETTY_GSON.toJson(parsed);
        } catch (RuntimeException ignored) {
            return input
                    .replace("\\r", "\r")
                    .replace("\\n", "\n")
                    .replace("\\t", "\t")
                    .replace("\\\"", "\"")
                    .replace("\\'", "'")
                    .replace("\\\\", "\\");
        }
    }

    public static JsonElement parse(String input) {
        return JsonParser.parseString(input);
    }
}
