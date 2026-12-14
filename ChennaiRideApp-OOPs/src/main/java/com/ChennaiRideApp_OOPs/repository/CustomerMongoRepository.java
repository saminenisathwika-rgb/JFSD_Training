package com.ChennaiRideApp_OOPs.repository;

import com.ChennaiRideApp_OOPs.document.CustomerDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CustomerMongoRepository extends MongoRepository<CustomerDocument, String> {
}
