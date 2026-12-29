package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class InvoiceRepository extends MongoCollectionRepository {
    public InvoiceRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "invoices");
    }
}
