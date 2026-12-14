package com.ChennaiRideApp_OOPs.repository;

import com.ChennaiRideApp_OOPs.document.SimulationRunDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SimulationRunMongoRepository extends MongoRepository<SimulationRunDocument, String> {
}
