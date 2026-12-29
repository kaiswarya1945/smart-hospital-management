package com.carepoint.backend.util;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DocumentMapperTest {

    @Test
    void publicUserNeverExposesPasswordHash() {
        Document user = new Document("_id", "usr_test")
            .append("email", "patient@example.com")
            .append("passwordHash", "secret-hash")
            .append("role", "PATIENT")
            .append("status", "ACTIVE")
            .append("profile", new Document("fullName", "Test Patient").append("allergies", List.of("Latex")))
            .append("mustChangePassword", false)
            .append("createdAt", new Date())
            .append("updatedAt", new Date());

        Map<String, Object> publicUser = DocumentMapper.publicUser(user);

        assertEquals("usr_test", publicUser.get("id"));
        assertEquals("patient@example.com", publicUser.get("email"));
        assertFalse(publicUser.containsKey("passwordHash"));
    }

    @Test
    void publicDocumentMapsIdAndConvertsDates() {
        Document document = new Document("_id", "appt_test")
            .append("status", "CONFIRMED")
            .append("startAt", new Date(0));

        Map<String, Object> publicDocument = DocumentMapper.publicDocument(document);

        assertEquals("appt_test", publicDocument.get("id"));
        assertFalse(publicDocument.containsKey("_id"));
        assertEquals("1970-01-01T00:00:00Z", publicDocument.get("startAt"));
    }
}
