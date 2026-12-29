package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TreatmentRepository extends MongoCollectionRepository {
    public TreatmentRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "treatments");
    }
}
