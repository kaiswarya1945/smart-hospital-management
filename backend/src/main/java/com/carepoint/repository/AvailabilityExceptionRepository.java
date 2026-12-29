package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AvailabilityExceptionRepository extends MongoCollectionRepository {
    public AvailabilityExceptionRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "availability_exceptions");
    }
}
