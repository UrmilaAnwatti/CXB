package com.uka.shop.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateProductRequest(
        @NotBlank(message = "Product name is required")
        String name,

        @NotNull(message = "Product price is required")
        @DecimalMin(value = "0.01",
                message = "Product price must be greater than zero")
        BigDecimal price,

        @NotNull
        @Min(value = 0, message = "Product stock cannot be negative")
        int stock
) {
}
