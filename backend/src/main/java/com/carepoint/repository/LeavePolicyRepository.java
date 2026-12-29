package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class LeavePolicyRepository extends MongoCollectionRepository {
    public LeavePolicyRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "leave_policies");
    }
}
