package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AuditEventRepository extends MongoCollectionRepository {
    public AuditEventRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "audit_events");
    }
}
