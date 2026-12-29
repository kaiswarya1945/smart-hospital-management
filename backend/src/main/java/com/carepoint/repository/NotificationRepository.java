package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationRepository extends MongoCollectionRepository {
    public NotificationRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "notifications");
    }
}
