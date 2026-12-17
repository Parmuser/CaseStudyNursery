package com.example.OrderService.Mapper;

import java.util.List;

import org.mapstruct.Mapper;

import com.example.OrderService.Dto.OrderRequest;
import com.example.OrderService.Dto.OrderResponse;
import com.example.OrderService.Dto.OrderItemResponse;
import com.example.OrderService.Entity.Order;
import com.example.OrderService.Entity.OrderItem;

@Mapper(componentModel = "spring")
public interface OrderMapper {

    Order toEntity(OrderRequest request);

    OrderResponse toResponse(Order order);

    OrderItemResponse toItemResponse(OrderItem item);

    List<OrderResponse> toResponseList(List<Order> orders);

    List<OrderItemResponse> toItemResponseList(List<OrderItem> items);
}

