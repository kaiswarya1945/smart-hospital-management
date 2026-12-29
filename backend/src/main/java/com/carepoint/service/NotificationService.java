package com.carepoint.backend.service;

import com.carepoint.backend.exception.ApiException;
import com.carepoint.backend.repository.NotificationRepository;
import com.carepoint.backend.util.DocumentMapper;
import org.bson.Document;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {
    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public List<Map<String,Object>> list(Authentication authentication) {
        return DocumentMapper.publicDocuments(notificationRepository.find(Query.query(Criteria.where("recipientId").is(authentication.getName()))
            .with(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("createdAt"))), Document.class));
    }

    public void read(Authentication authentication, String id) {
        Document notification=notificationRepository.findById(id,Document.class);
        if(notification==null) throw new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND","Notification not found");
        if(!authentication.getName().equals(notification.getString("recipientId"))) throw new ApiException(HttpStatus.FORBIDDEN,"FORBIDDEN","Cannot read another user's notification");
        notificationRepository.updateFirst(Query.query(Criteria.where("_id").is(id)),new Update().set("readAt",new Date()));
    }

    public void readAll(Authentication authentication) {
        notificationRepository.updateMulti(Query.query(Criteria.where("recipientId").is(authentication.getName()).and("readAt").is(null)),
            new Update().set("readAt",new Date()));
    }
}
