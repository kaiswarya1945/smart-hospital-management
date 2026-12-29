package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository extends MongoCollectionRepository {
    public UserRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "users");
    }
}
