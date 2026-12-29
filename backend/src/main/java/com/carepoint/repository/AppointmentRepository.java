package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AppointmentRepository extends MongoCollectionRepository {
    public AppointmentRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "appointments");
    }
}
