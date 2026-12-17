package com.example.order_tracking.Client;
import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

import com.example.order_tracking.Dto.AssignedOrderResponse;


@FeignClient(
    name = "ORDER-SERVICE",
    url = "${order.service.url}"
)
public interface OrderServiceClient {

    @GetMapping("/orders/agent/my-orders")
    List<AssignedOrderResponse> getMyAssignedOrders(
        @RequestHeader("Authorization") String token
    );
}
