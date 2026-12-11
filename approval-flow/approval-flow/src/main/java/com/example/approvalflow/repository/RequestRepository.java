package com.example.approvalflow.repository;

import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.model.ApprovalRequest;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface RequestRepository extends MongoRepository<ApprovalRequest, String> {
    Optional<ApprovalRequest> findByRequestNo(String requestNo);
    boolean existsByRequestNo(String requestNo);

    // "CreatedByUserId" is resolved to the embedded field createdBy.userId
    List<ApprovalRequest> findByCreatedByUserIdAndDeletedFalse(String userId);

    List<ApprovalRequest> findByAssignedReviewerUserIdAndStatusAndDeletedFalse(
            String reviewerId, RequestStatus status);

    // used by RequestNumberService to find the highest number issued for a year
    Optional<ApprovalRequest> findFirstByRequestNoStartingWithOrderByRequestNoDesc(String prefix);
}
