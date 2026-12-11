package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

/** Body for approve / reject. A reason is mandatory when rejecting. */
public record RequestDecisionDto(
        @NotBlank String reviewerUserId,
        String reason
) {}
