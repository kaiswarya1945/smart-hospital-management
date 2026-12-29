package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepository extends MongoCollectionRepository {
    public PaymentRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "payments");
    }
}
