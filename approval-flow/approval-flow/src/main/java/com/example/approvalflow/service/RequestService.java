package com.example.approvalflow.service;

import com.example.approvalflow.common.PageResponse;
import com.example.approvalflow.config.WorkflowProperties;
import com.example.approvalflow.dto.*;
import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.enums.Role;
import com.example.approvalflow.exception.BadRequestException;
import com.example.approvalflow.exception.ForbiddenException;
import com.example.approvalflow.exception.ResourceNotFoundException;
import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.model.ApprovalRequest.*;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.RequestRepository;
import com.example.approvalflow.repository.UserRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Workflow:  DRAFT -> PENDING -> APPROVED | REJECTED | ESCALATED -> CLOSED (-> archived)
 *
 * Note: saving a request and updating a user's activeRequestCount are two separate writes.
 * Use a MongoDB replica set + @Transactional if you need them to be atomic.
 */
@Service
public class RequestService {

    private final RequestRepository requestRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final RequestNumberService requestNumberService;
    private final MongoTemplate mongoTemplate;
    private final WorkflowProperties workflowProperties;

    public RequestService(RequestRepository requestRepository,
                          UserRepository userRepository,
                          UserService userService,
                          RequestNumberService requestNumberService,
                          MongoTemplate mongoTemplate,
                          WorkflowProperties workflowProperties) {
        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
        this.userService = userService;
        this.requestNumberService = requestNumberService;
        this.mongoTemplate = mongoTemplate;
        this.workflowProperties = workflowProperties;
    }

    // ===================== CREATE =====================

    public ApprovalRequest create(CreateRequestDto dto) {
        User creator = userService.getActiveUser(dto.createdByUserId(), "Creator");
        Instant now = Instant.now();

        ApprovalRequest request = new ApprovalRequest();
        request.setTitle(dto.title().trim());
        request.setDescription(dto.description().trim());
        request.setCategory(dto.category());
        request.setPriority(dto.priority());
        request.setStatus(RequestStatus.DRAFT);
        request.setCreatedBy(new UserSnapshot(creator.getId(), creator.getName()));
        request.setCreatedAt(now);
        request.setUpdatedAt(now);
        addHistory(request, "CREATED", null, RequestStatus.DRAFT, creator, "Request created");

        for (int attempt = 1; ; attempt++) {
            request.setRequestNo(requestNumberService.next());
            try {
                return requestRepository.save(request);
            } catch (DuplicateKeyException e) {
                requestNumberService.reset();           // re-sync counter with MongoDB
                if (attempt >= 3) throw e;
            }
        }
    }

    // ===================== READ =====================

    public PageResponse<RequestResponseDto> list(RequestStatus status, RequestCategory category,
                                                 RequestPriority priority, int page, int size) {
        Criteria criteria = Criteria.where("deleted").ne(true);   // hide soft-deleted
        if (status != null)   criteria = criteria.and("status").is(status);
        if (category != null) criteria = criteria.and("category").is(category);
        if (priority != null) criteria = criteria.and("priority").is(priority);

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);

        Query query = new Query(criteria);
        long total = mongoTemplate.count(query, ApprovalRequest.class);   // count BEFORE paging
        query.with(PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));

        List<RequestResponseDto> items = mongoTemplate.find(query, ApprovalRequest.class)
                .stream().map(RequestResponseDto::from).toList();
        int totalPages = (int) Math.ceil((double) total / safeSize);
        return new PageResponse<>(items, safePage, safeSize, total, totalPages);
    }

    public ApprovalRequest getById(String id) {
        ApprovalRequest r = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
        if (r.isDeleted()) {
            throw new ResourceNotFoundException("Request not found");
        }
        return r;
    }

    public List<ApprovalRequest> findByUser(String userId) {
        userService.getUser(userId);   // 404 if the user does not exist
        return requestRepository.findByCreatedByUserIdAndDeletedFalse(userId);
    }

    // ===================== SUBMIT =====================

    public ApprovalRequest submit(String id, SubmitRequestDto dto) {
        ApprovalRequest request = getById(id);
        User submitter = userService.getActiveUser(dto.submittedByUserId(), "Submitter");
        requireOwnerOrAdmin(request, submitter, "submit");
        requireStatus(request, "submitted", RequestStatus.DRAFT);

        User creator = userService.getUser(request.getCreatedBy().getUserId());
        User reviewer = chooseReviewer(dto.reviewerUserId(), creator);

        Instant now = Instant.now();
        RequestStatus from = request.getStatus();
        request.setStatus(RequestStatus.PENDING);
        request.setSubmittedAt(now);
        request.setAssignedReviewer(new UserSnapshot(reviewer.getId(), reviewer.getName()));
        request.setSla(new SlaInfo(
                now.plus(Duration.ofHours(workflowProperties.slaHoursFor(request.getPriority()))),
                false, null));
        request.setUpdatedAt(now);
        addHistory(request, "SUBMITTED", from, RequestStatus.PENDING, submitter,
                "Assigned to " + reviewer.getName());

        ApprovalRequest saved = requestRepository.save(request);
        userService.adjustActiveRequestCount(creator, +1);
        return saved;
    }

    private User chooseReviewer(String reviewerUserId, User creator) {
        if (reviewerUserId != null && !reviewerUserId.isBlank()) {
            User reviewer = userService.getActiveUser(reviewerUserId, "Reviewer");
            if (reviewer.getRole() == Role.USER) {
                throw new BadRequestException("Assigned reviewer must have role REVIEWER or ADMIN");
            }
            if (reviewer.getId().equals(creator.getId())) {
                throw new BadRequestException("You cannot assign your own request to yourself");
            }
            return reviewer;
        }
        return userRepository.findByRoleAndActiveTrue(Role.REVIEWER).stream()
                .filter(u -> !u.getId().equals(creator.getId()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("No active reviewer available"));
    }

    // ===================== APPROVE / REJECT =====================

    public ApprovalRequest approve(String id, RequestDecisionDto dto) {
        return decide(id, dto, true);
    }

    public ApprovalRequest reject(String id, RequestDecisionDto dto) {
        if (dto.reason() == null || dto.reason().isBlank()) {
            throw new BadRequestException("A reason is required when rejecting a request");
        }
        return decide(id, dto, false);
    }

    private ApprovalRequest decide(String id, RequestDecisionDto dto, boolean approve) {
        ApprovalRequest request = getById(id);
        User reviewer = userService.getActiveUser(dto.reviewerUserId(), "Reviewer");

        if (reviewer.getRole() == Role.USER) {
            throw new ForbiddenException("Only a REVIEWER or ADMIN can approve or reject requests");
        }
        if (reviewer.getId().equals(request.getCreatedBy().getUserId())) {
            throw new ForbiddenException("You cannot approve or reject your own request");
        }
        requireStatus(request, "approved or rejected", RequestStatus.PENDING, RequestStatus.ESCALATED);

        // A PENDING request can only be decided by its assigned reviewer (or an ADMIN).
        // An ESCALATED request can be decided by any REVIEWER / ADMIN.
        if (request.getStatus() == RequestStatus.PENDING
                && reviewer.getRole() == Role.REVIEWER
                && request.getAssignedReviewer() != null
                && !reviewer.getId().equals(request.getAssignedReviewer().getUserId())) {
            throw new ForbiddenException("This request is assigned to "
                    + request.getAssignedReviewer().getName());
        }

        Instant now = Instant.now();
        RequestStatus from = request.getStatus();
        RequestStatus to = approve ? RequestStatus.APPROVED : RequestStatus.REJECTED;
        String outcome = to.name();

        request.setStatus(to);
        request.setDecision(new Decision(outcome, actorOf(reviewer), dto.reason(), now));
        request.setUpdatedAt(now);
        addHistory(request, outcome, from, to, reviewer, dto.reason());

        ApprovalRequest saved = requestRepository.save(request);
        userRepository.findById(request.getCreatedBy().getUserId())
                .ifPresent(creator -> userService.adjustActiveRequestCount(creator, -1));
        return saved;
    }

    // ===================== ESCALATE =====================

    public ApprovalRequest escalate(String id, RequestActionDto dto) {
        ApprovalRequest request = getById(id);
        User actor = userService.getActiveUser(dto.actorUserId(), "Actor");
        if (actor.getRole() == Role.USER) {
            throw new ForbiddenException("Only a REVIEWER or ADMIN can escalate requests");
        }
        requireStatus(request, "escalated", RequestStatus.PENDING);

        Instant now = Instant.now();
        SlaInfo sla = request.getSla();
        if (sla == null || sla.getDueAt() == null || now.isBefore(sla.getDueAt())) {
            throw new BadRequestException("SLA has not been breached yet - cannot escalate");
        }

        RequestStatus from = request.getStatus();
        sla.setBreached(true);
        sla.setBreachedAt(now);
        request.setStatus(RequestStatus.ESCALATED);
        request.setEscalatedAt(now);
        request.setUpdatedAt(now);
        addHistory(request, "ESCALATED", from, RequestStatus.ESCALATED, actor,
                orDefault(dto.remarks(), "SLA breached"));
        return requestRepository.save(request);
    }

    // ===================== CLOSE / ARCHIVE / SOFT DELETE =====================

    public ApprovalRequest close(String id, RequestActionDto dto) {
        ApprovalRequest request = getById(id);
        User actor = userService.getActiveUser(dto.actorUserId(), "Actor");
        requireOwnerOrAdmin(request, actor, "close");
        requireStatus(request, "closed", RequestStatus.APPROVED, RequestStatus.REJECTED);

        Instant now = Instant.now();
        RequestStatus from = request.getStatus();
        request.setStatus(RequestStatus.CLOSED);
        request.setClosedAt(now);
        request.setUpdatedAt(now);
        addHistory(request, "CLOSED", from, RequestStatus.CLOSED, actor, orDefault(dto.remarks(), "Request closed"));
        return requestRepository.save(request);
    }

    public ApprovalRequest archive(String id, RequestActionDto dto) {
        ApprovalRequest request = getById(id);
        User actor = userService.getActiveUser(dto.actorUserId(), "Actor");
        requireOwnerOrAdmin(request, actor, "archive");
        requireStatus(request, "archived", RequestStatus.CLOSED);
        if (request.isArchived()) {
            throw new BadRequestException("Request is already archived");
        }

        Instant now = Instant.now();
        request.setArchived(true);
        request.setArchivedAt(now);
        request.setUpdatedAt(now);
        addHistory(request, "ARCHIVED", request.getStatus(), request.getStatus(), actor,
                orDefault(dto.remarks(), "Request archived"));
        return requestRepository.save(request);
    }

    /** Soft delete: the document stays in MongoDB with deleted=true. */
    public void softDelete(String id, String actorUserId) {
        ApprovalRequest request = getById(id);
        User actor = userService.getActiveUser(actorUserId, "Actor");
        requireOwnerOrAdmin(request, actor, "delete");
        if (actor.getRole() != Role.ADMIN && request.getStatus() != RequestStatus.DRAFT) {
            throw new ForbiddenException("Only an ADMIN can delete a request that is no longer a DRAFT");
        }

        boolean wasInFlight = request.getStatus() == RequestStatus.PENDING
                || request.getStatus() == RequestStatus.ESCALATED;

        Instant now = Instant.now();
        request.setDeleted(true);
        request.setDeletedAt(now);
        request.setUpdatedAt(now);
        addHistory(request, "DELETED", request.getStatus(), request.getStatus(), actor, "Soft deleted");
        requestRepository.save(request);

        if (wasInFlight) {
            userRepository.findById(request.getCreatedBy().getUserId())
                    .ifPresent(creator -> userService.adjustActiveRequestCount(creator, -1));
        }
    }

    // ===================== helpers =====================

    private void requireStatus(ApprovalRequest r, String verb, RequestStatus... allowed) {
        for (RequestStatus s : allowed) {
            if (r.getStatus() == s) return;
        }
        throw new BadRequestException("Request in status " + r.getStatus()
                + " cannot be " + verb + ". Allowed status: " + java.util.Arrays.toString(allowed));
    }

    private void requireOwnerOrAdmin(ApprovalRequest r, User actor, String verb) {
        boolean owner = actor.getId().equals(r.getCreatedBy().getUserId());
        if (!owner && actor.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only the request owner or an ADMIN can " + verb + " this request");
        }
    }

    private DecisionActor actorOf(User u) {
        return new DecisionActor(u.getId(), u.getName(), u.getRole().name());
    }

    private void addHistory(ApprovalRequest r, String action, RequestStatus from, RequestStatus to,
                            User actor, String remarks) {
        r.getHistory().add(new HistoryEntry(action, from, to, actorOf(actor), remarks, Instant.now()));
    }

    private String orDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
