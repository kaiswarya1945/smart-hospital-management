package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PrescriptionRepository extends MongoCollectionRepository {
    public PrescriptionRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "prescriptions");
    }
}
