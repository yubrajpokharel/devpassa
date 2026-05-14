package com.devpassa.intellij.tool;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.Locale;

public final class JwtTools {
    private static final Gson PRETTY_GSON = new GsonBuilder()
            .disableHtmlEscaping()
            .setPrettyPrinting()
            .create();
    private static final Gson COMPACT_GSON = new GsonBuilder()
            .disableHtmlEscaping()
            .create();

    private JwtTools() {
    }

    public record DecodedJwt(JsonObject header, JsonObject payload, String signature, String signingInput) {
        public String asPrettyJson() {
            JsonObject object = new JsonObject();
            object.add("header", header);
            object.add("payload", payload);
            object.addProperty("signature", signature);
            return pretty(object);
        }
    }

    public record EncodedJwt(String token, String signature) {
    }

    public static DecodedJwt decode(String token) {
        String[] parts = token.trim().split("\\.", -1);

        if (parts.length != 3) {
            throw new IllegalArgumentException("Invalid JWT: expected header.payload.signature.");
        }

        return new DecodedJwt(
                parseJwtPart(parts[0], "header"),
                parseJwtPart(parts[1], "payload"),
                parts[2],
                parts[0] + "." + parts[1]
        );
    }

    public static EncodedJwt encode(String headerJson, String payloadJson, String algorithm, char[] secret) {
        JsonObject header = parseObject(headerJson, "header");
        JsonObject payload = parseObject(payloadJson, "payload");
        String alg = normalizeAlgorithm(algorithm);

        header.addProperty("alg", alg);
        if (!header.has("typ")) {
            header.addProperty("typ", "JWT");
        }

        String encodedHeader = base64UrlEncode(COMPACT_GSON.toJson(header).getBytes(StandardCharsets.UTF_8));
        String encodedPayload = base64UrlEncode(COMPACT_GSON.toJson(payload).getBytes(StandardCharsets.UTF_8));
        String signingInput = encodedHeader + "." + encodedPayload;
        String signature = createSignature(signingInput, alg, secret);

        return new EncodedJwt(signingInput + "." + signature, signature);
    }

    public static String pretty(JsonElement element) {
        return PRETTY_GSON.toJson(element);
    }

    public static String compact(JsonElement element) {
        return COMPACT_GSON.toJson(element);
    }

    public static String getString(JsonObject object, String key) {
        JsonElement element = object.get(key);

        if (element == null || element.isJsonNull()) {
            return "";
        }

        if (element.isJsonPrimitive()) {
            return element.getAsString();
        }

        return pretty(element);
    }

    public static Long getLong(JsonObject object, String key) {
        JsonElement element = object.get(key);

        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return null;
        }

        try {
            return element.getAsLong();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static JsonObject parseJwtPart(String part, String label) {
        try {
            String decoded = new String(base64UrlDecode(part), StandardCharsets.UTF_8);
            return parseObject(decoded, label);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid JWT " + label + ": " + e.getMessage(), e);
        }
    }

    private static JsonObject parseObject(String json, String label) {
        JsonElement element = JsonParser.parseString(json);

        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("JWT " + label + " must be a JSON object.");
        }

        return element.getAsJsonObject();
    }

    private static String normalizeAlgorithm(String algorithm) {
        String alg = algorithm == null || algorithm.isBlank()
                ? "none"
                : algorithm.trim().toUpperCase(Locale.ROOT);

        return switch (alg) {
            case "NONE" -> "none";
            case "HS256", "HS384", "HS512" -> alg;
            default -> throw new IllegalArgumentException("Unsupported JWT algorithm: " + algorithm);
        };
    }

    private static String createSignature(String signingInput, String algorithm, char[] secret) {
        if ("none".equals(algorithm)) {
            return "";
        }

        if (secret == null || secret.length == 0) {
            throw new IllegalArgumentException("Secret is required for " + algorithm + ".");
        }

        try {
            String macAlgorithm = switch (algorithm) {
                case "HS256" -> "HmacSHA256";
                case "HS384" -> "HmacSHA384";
                case "HS512" -> "HmacSHA512";
                default -> throw new IllegalArgumentException("Unsupported JWT algorithm: " + algorithm);
            };
            Mac mac = Mac.getInstance(macAlgorithm);
            mac.init(new SecretKeySpec(new String(secret).getBytes(StandardCharsets.UTF_8), macAlgorithm));
            return base64UrlEncode(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Unable to sign JWT: " + e.getMessage(), e);
        }
    }

    private static String base64UrlEncode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] base64UrlDecode(String value) {
        return Base64.getUrlDecoder().decode(value);
    }
}
