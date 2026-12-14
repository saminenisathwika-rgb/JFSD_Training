package com.ChennaiRideApp_OOPs.repository;

import com.ChennaiRideApp_OOPs.document.RideDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface RideMongoRepository extends MongoRepository<RideDocument, String> {
    List<RideDocument> findByStatus(String status);
}
