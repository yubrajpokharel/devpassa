package com.devpassa.intellij.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import javax.swing.tree.DefaultMutableTreeNode;
import java.util.Map;

final class JsonViewSupport {
    private JsonViewSupport() {
    }

    static final class NodeData {
        final String label;
        final String path;
        final JsonElement element;

        NodeData(String label, String path, JsonElement element) {
            this.label = label;
            this.path = path;
            this.element = element;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    static DefaultMutableTreeNode buildTree(JsonElement root) {
        String rootLabel = "$ " + summary(root);
        return buildTreeNode("$", rootLabel, root);
    }

    static DefaultMutableTreeNode buildTreeNode(String path, String label, JsonElement element) {
        DefaultMutableTreeNode node = new DefaultMutableTreeNode(new NodeData(label, path, element));

        if (element == null || element.isJsonNull()) {
            return node;
        }

        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                String key = entry.getKey();
                JsonElement child = entry.getValue();
                String childPath = childPath(path, key);
                String childLabel = key + ": " + summary(child);
                node.add(buildTreeNode(childPath, childLabel, child));
            }
            return node;
        }

        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                JsonElement child = array.get(i);
                String childPath = path + "[" + i + "]";
                String childLabel = "[" + i + "]: " + summary(child);
                node.add(buildTreeNode(childPath, childLabel, child));
            }
        }

        return node;
    }

    static String summary(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return "null";
        }

        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            int count = object.size();
            return "Object (" + count + " " + (count == 1 ? "property" : "properties") + ")";
        }

        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            int count = array.size();
            return "Array (" + count + " " + (count == 1 ? "item" : "items") + ")";
        }

        if (element.isJsonPrimitive()) {
            JsonPrimitive primitive = element.getAsJsonPrimitive();
            if (primitive.isString()) {
                return quote(primitive.getAsString());
            }
            return primitive.getAsString();
        }

        return element.toString();
    }

    static String tableKeyLabel(JsonElement container, int index, String key) {
        if (container != null && container.isJsonArray()) {
            return "[" + index + "]";
        }
        return key;
    }

    static String childPath(String parentPath, String key) {
        if (key == null) {
            return parentPath;
        }

        if (key.matches("^[A-Za-z_][A-Za-z0-9_]*$")) {
            return parentPath + "." + key;
        }

        return parentPath + "[\"" + key.replace("\\", "\\\\").replace("\"", "\\\"") + "\"]";
    }

    private static String quote(String value) {
        if (value == null) {
            return "\"\"";
        }

        String escaped = value
                .replace("\\", "\\\\")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t")
                .replace("\"", "\\\"");

        return "\"" + escaped + "\"";
    }
}

