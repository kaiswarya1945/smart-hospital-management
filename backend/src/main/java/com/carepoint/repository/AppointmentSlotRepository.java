package com.carepoint.backend.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AppointmentSlotRepository extends MongoCollectionRepository {
    public AppointmentSlotRepository(MongoTemplate mongoTemplate) {
        super(mongoTemplate, "appointment_slots");
    }
}
