package com.example.OrderService.Dto;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import lombok.Data;

@Data
public class AssignDeliveryAgentRequest {

    @NotNull(message = "Delivery agent ID is required")
    @Positive(message = "Delivery agent ID must be positive")
    private Long deliveryAgentId;
}
