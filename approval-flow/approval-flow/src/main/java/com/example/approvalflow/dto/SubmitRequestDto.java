package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

/** reviewerUserId is optional; if omitted the first active REVIEWER is assigned. */
public record SubmitRequestDto(
        @NotBlank String submittedByUserId,
        String reviewerUserId
) {}
