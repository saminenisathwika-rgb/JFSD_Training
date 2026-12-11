package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotNull;

public record ActiveStatusDto(@NotNull Boolean active) {}
