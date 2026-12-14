package com.ChennaiRideApp_OOPs.repository;

import com.ChennaiRideApp_OOPs.document.CaptainDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface CaptainMongoRepository extends MongoRepository<CaptainDocument, String> {
    List<CaptainDocument> findByVehicleType(String vehicleType);
}
