package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class LeaveRequestRepository extends MongoCollectionRepository {
    public LeaveRequestRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "leave_requests");
    }
}
