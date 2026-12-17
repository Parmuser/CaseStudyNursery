package com.example.PaymentService.Mapper;

import org.mapstruct.Mapper;

import com.example.PaymentService.Dto.PaymentResponse;
import com.example.PaymentService.Entity.Payment;

@Mapper(componentModel = "spring")
public interface PaymentMapper {

    PaymentResponse toResponse(Payment payment);
}
