package com.example.OrderService.Client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import com.example.OrderService.Dto.CreateTrackingRequest;
import com.example.OrderService.Dto.TrackingResponse;
import com.example.OrderService.Dto.UpdateTrackingRequest;


@FeignClient(
	    name = "TRACKING-SERVICE",
	    url = "${tracking.service.url}"
	)
	public interface TrackingClient {

	    @PostMapping("/tracking/internal/orders")
	    void createTracking(
	        @RequestHeader("X-Internal-Service-Key") String secret,
	        @RequestBody CreateTrackingRequest request
	    );

	    @PutMapping("/tracking/internal/orders/{orderId}")
	    void updateTracking(
	        @RequestHeader("X-Internal-Service-Key") String secret,
	        @PathVariable("orderId") Long orderId,
	        @RequestBody UpdateTrackingRequest request
	    );
	    
	    @GetMapping("/tracking/orders/{orderId}")
	    TrackingResponse getTrackingByOrderId(
	            @RequestHeader("Authorization") String token,
	            @PathVariable("orderId") Long orderId
	    );
	}
