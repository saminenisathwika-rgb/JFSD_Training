package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

/** Generic body for escalate / close / archive. */
public record RequestActionDto(
        @NotBlank String actorUserId,
        String remarks
) {}
