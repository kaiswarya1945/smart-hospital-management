package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DepartmentRepository extends MongoCollectionRepository {
    public DepartmentRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "departments");
    }
}
