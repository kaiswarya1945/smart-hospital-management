package com.carepoint.backend.util;

import org.bson.Document;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DocumentMapper {
    private DocumentMapper() {}

    public static String id() {
        return "cpt_" + UUID.randomUUID().toString().replace("-", "");
    }

    public static Map<String, Object> publicUser(Document user) {
        Document profile = (Document) user.get("profile");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", user.getString("_id"));
        result.put("email", user.getString("email"));
        result.put("role", user.getString("role"));
        result.put("status", user.getString("status"));
        result.put("profile", profile);
        result.put("mustChangePassword", user.get("mustChangePassword"));
        result.put("createdAt", instant(user.get("createdAt")));
        result.put("updatedAt", instant(user.get("updatedAt")));
        return result;
    }

    public static Map<String, Object> publicDocument(Document document) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : document.entrySet()) {
            if ("passwordHash".equals(entry.getKey()) || "_class".equals(entry.getKey())) continue;
            String key = "_id".equals(entry.getKey()) ? "id" : entry.getKey();
            result.put(key, convert(entry.getValue()));
        }
        return result;
    }

    public static List<Map<String, Object>> publicDocuments(List<Document> documents) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Document document : documents) result.add(publicDocument(document));
        return result;
    }

    private static Object convert(Object value) {
        if (value instanceof Document document) {
            Map<String, Object> map = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : document.entrySet()) {
                String key = "_id".equals(entry.getKey()) ? "id" : entry.getKey();
                map.put(key, convert(entry.getValue()));
            }
            return map;
        }
        if (value instanceof List<?> list) {
            List<Object> result = new ArrayList<>();
            for (Object item : list) result.add(convert(item));
            return result;
        }
        if (value instanceof Date date) return date.toInstant().toString();
        if (value instanceof Instant instant) return instant.toString();
        if (value instanceof ObjectId objectId) return objectId.toHexString();
        return value;
    }

    private static String instant(Object value) {
        if (value instanceof Date date) return date.toInstant().toString();
        if (value instanceof Instant instant) return instant.toString();
        return null;
    }
}
