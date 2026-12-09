package com.example.project.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record ProductOrderRequest(
        String userId,
        @NotBlank String customerName,
        String phone,
        @NotEmpty List<@Valid Line> items) {

    public record Line(@NotBlank String productId, @Min(1) int quantity) {}
}
