package com.immogest.ms.notificationservice.repository;

import com.immogest.ms.notificationservice.document.NotificationDocument;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface NotificationRepository extends MongoRepository<NotificationDocument, String> {

    List<NotificationDocument> findByDestinataireIdOrderByDateCreationDesc(Long destinataireId);

    List<NotificationDocument> findByDestinataireIdAndLuFalseOrderByDateCreationDesc(Long destinataireId);
}
