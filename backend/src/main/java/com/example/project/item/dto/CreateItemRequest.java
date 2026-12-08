package com.example.project.item.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateItemRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 1000) String description
) {}
