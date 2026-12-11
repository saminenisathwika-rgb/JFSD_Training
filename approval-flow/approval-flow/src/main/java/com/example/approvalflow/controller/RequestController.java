package com.example.approvalflow.controller;

import com.example.approvalflow.common.ApiResponse;
import com.example.approvalflow.common.PageResponse;
import com.example.approvalflow.dto.*;
import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.service.RequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RequestResponseDto>> create(@Valid @RequestBody CreateRequestDto dto) {
        var saved = requestService.create(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Request created", toDto(saved)));
    }

    @GetMapping
    public ApiResponse<PageResponse<RequestResponseDto>> list(
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) RequestCategory category,
            @RequestParam(required = false) RequestPriority priority,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success("Requests fetched",
                requestService.list(status, category, priority, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<RequestResponseDto> get(@PathVariable String id) {
        return ApiResponse.success("Request fetched", toDto(requestService.getById(id)));
    }

    @GetMapping("/by-user/{userId}")
    public ApiResponse<List<RequestResponseDto>> byUser(@PathVariable String userId) {
        var list = requestService.findByUser(userId).stream().map(this::toDto).toList();
        return ApiResponse.success("User requests fetched", list);
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<RequestResponseDto> submit(@PathVariable String id,
                                                  @Valid @RequestBody SubmitRequestDto dto) {
        return ApiResponse.success("Request submitted", toDto(requestService.submit(id, dto)));
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<RequestResponseDto> approve(@PathVariable String id,
                                                   @Valid @RequestBody RequestDecisionDto dto) {
        return ApiResponse.success("Request approved", toDto(requestService.approve(id, dto)));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<RequestResponseDto> reject(@PathVariable String id,
                                                  @Valid @RequestBody RequestDecisionDto dto) {
        return ApiResponse.success("Request rejected", toDto(requestService.reject(id, dto)));
    }

    @PostMapping("/{id}/escalate")
    public ApiResponse<RequestResponseDto> escalate(@PathVariable String id,
                                                    @Valid @RequestBody RequestActionDto dto) {
        return ApiResponse.success("Request escalated", toDto(requestService.escalate(id, dto)));
    }

    @PostMapping("/{id}/close")
    public ApiResponse<RequestResponseDto> close(@PathVariable String id,
                                                 @Valid @RequestBody RequestActionDto dto) {
        return ApiResponse.success("Request closed", toDto(requestService.close(id, dto)));
    }

    @PostMapping("/{id}/archive")
    public ApiResponse<RequestResponseDto> archive(@PathVariable String id,
                                                   @Valid @RequestBody RequestActionDto dto) {
        return ApiResponse.success("Request archived", toDto(requestService.archive(id, dto)));
    }

    /** Soft delete. Usage: DELETE /api/requests/{id}?actorUserId=... */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable String id, @RequestParam String actorUserId) {
        requestService.softDelete(id, actorUserId);
        return ApiResponse.success("Request deleted", null);
    }

    private RequestResponseDto toDto(ApprovalRequest r) {
        return RequestResponseDto.from(r);
    }
}
