package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.List;

public abstract class MongoCollectionRepository {
    private final MongoTemplate mongoTemplate;
    private final String collectionName;

    protected MongoCollectionRepository(MongoTemplate mongoTemplate, String collectionName) {
        this.mongoTemplate = mongoTemplate;
        this.collectionName = collectionName;
    }

    public boolean exists(Query query) {
        return mongoTemplate.exists(query, collectionName);
    }

    public <T> T insert(T document) {
        return mongoTemplate.insert(document, collectionName);
    }

    public <T> T findOne(Query query, Class<T> entityClass) {
        return mongoTemplate.findOne(query, entityClass, collectionName);
    }

    public <T> List<T> find(Query query, Class<T> entityClass) {
        return mongoTemplate.find(query, entityClass, collectionName);
    }

    public <T> T findById(Object id, Class<T> entityClass) {
        return mongoTemplate.findById(id, entityClass, collectionName);
    }

    public <T> T findAndModify(Query query, Update update, FindAndModifyOptions options, Class<T> entityClass) {
        return mongoTemplate.findAndModify(query, update, options, entityClass, collectionName);
    }

    public void updateFirst(Query query, Update update) {
        mongoTemplate.updateFirst(query, update, collectionName);
    }

    public void updateMulti(Query query, Update update) {
        mongoTemplate.updateMulti(query, update, collectionName);
    }

    public long count(Query query) {
        return mongoTemplate.count(query, collectionName);
    }

    public void remove(Query query) {
        mongoTemplate.remove(query, collectionName);
    }

    public <T> List<T> findAll(Class<T> entityClass) {
        return mongoTemplate.findAll(entityClass, collectionName);
    }
}
