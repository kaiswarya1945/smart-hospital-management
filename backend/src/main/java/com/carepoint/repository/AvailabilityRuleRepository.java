package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AvailabilityRuleRepository extends MongoCollectionRepository {
    public AvailabilityRuleRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "availability_rules");
    }
}
