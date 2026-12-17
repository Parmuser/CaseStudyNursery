
package com.example.OrderService.ServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Dto.CreateTrackingRequest;
import com.example.OrderService.Dto.OrderRequest;
import com.example.OrderService.Dto.OrderResponse;
import com.example.OrderService.Dto.PlantResponse;
import com.example.OrderService.Dto.ReservationRequest;
import com.example.OrderService.Dto.TrackingResponse;
import com.example.OrderService.Dto.UpdateTrackingRequest;
import com.example.OrderService.Dto.UserProfileResponse;
import com.example.OrderService.Entity.Cart;
import com.example.OrderService.Entity.CartItem;
import com.example.OrderService.Entity.Order;
import com.example.OrderService.Entity.OrderItem;
import com.example.OrderService.Entity.OrderStatus;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Mapper.OrderMapper;
import com.example.OrderService.Repository.CartItemRepository;
import com.example.OrderService.Repository.CartRepository;
import com.example.OrderService.Repository.OrderRepository;
import com.example.OrderService.Service.OrderService;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderRepository repo;
    private final OrderMapper mapper;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final SagaTrackingService sagaTrackingService;
    private final OrderSagaPersistenceService orderSagaPersistenceService;
    private final OrderClientService orderClientService;

    @Value("${internal.service.secret}")
    private String internalServiceSecret;

    @Override
    @Transactional
    public OrderResponse createOrder(OrderRequest request, Jwt jwt) {

        if (request == null) {
            throw new OrderServiceException(
                    "Order request cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (jwt == null) {
            throw new OrderServiceException(
                    "Authentication is required",
                    HttpStatus.UNAUTHORIZED
            );
        }

        log.info(
                "Creating single-plant order. Customer={}, PlantId={}, Quantity={}",
                jwt.getSubject(),
                request.getPlantId(),
                request.getQuantity()
        );

        if (request.getPlantId() == null) {
            throw new OrderServiceException(
                    "Plant ID is required",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new OrderServiceException(
                    "Quantity must be greater than zero",
                    HttpStatus.BAD_REQUEST
            );
        }

        String customerEmail = jwt.getSubject();

        if (customerEmail == null || customerEmail.isBlank()) {
            throw new OrderServiceException(
                    "Customer email is missing from JWT",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String token = "Bearer " + jwt.getTokenValue();
        String deliveryAddress = getDeliveryAddress(token);

        if (deliveryAddress.isBlank()) {
            throw new OrderServiceException(
                    "Please update your delivery address in your profile",
                    HttpStatus.BAD_REQUEST
            );
        }

        log.info(
                "Delivery address retrieved for customer={}",
                customerEmail
        );

        PlantResponse plant = orderClientService.getProductById(
                token,
                request.getPlantId()
        );

        if (plant == null) {
            throw new OrderServiceException(
                    "Plant not found",
                    HttpStatus.NOT_FOUND
            );
        }

        if (plant.getPrice() == null || plant.getPrice() < 0) {
            throw new OrderServiceException(
                    "Invalid plant price",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (plant.getStock() == null ||
                request.getQuantity() > plant.getStock()) {
            throw new OrderServiceException(
                    "Insufficient plant stock",
                    HttpStatus.CONFLICT
            );
        }

        log.info(
                "Plant validated. PlantId={}, AvailableStock={}, Price={}",
                plant.getId(),
                plant.getStock(),
                plant.getPrice()
        );

        Order order = mapper.toEntity(request);
        order.setDeliveryAddress(deliveryAddress);
        order.setCustomerEmail(customerEmail);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setOrderDate(LocalDateTime.now());
        order.setTotalAmount(
                request.getQuantity() * plant.getPrice()
        );

        Order savedOrder =
                orderSagaPersistenceService.saveOrderAndCreateSaga(order);

        log.info(
                "Order and Saga created. OrderId={}, Status={}, TotalAmount={}",
                savedOrder.getId(),
                savedOrder.getStatus(),
                savedOrder.getTotalAmount()
        );

        ReservationRequest reservation = buildReservation(
                savedOrder.getId(),
                request.getPlantId(),
                request.getQuantity()
        );

        boolean reservationSuccessful = false;

        try {

            reserve(reservation, token);
            reservationSuccessful = true;

            sagaTrackingService.updateStatus(
                    savedOrder.getId(),
                    SagaStatus.STOCK_RESERVED
            );

            log.info(
                    "Saga moved to STOCK_RESERVED. OrderId={}",
                    savedOrder.getId()
            );

            sagaTrackingService.updateStatus(
                    savedOrder.getId(),
                    SagaStatus.PAYMENT_PENDING
            );

            log.info(
                    "Saga moved to PAYMENT_PENDING. OrderId={}",
                    savedOrder.getId()
            );

            log.info(
                    "Single-plant order created successfully. OrderId={}",
                    savedOrder.getId()
            );

            return mapper.toResponse(savedOrder);

        } catch (RuntimeException ex) {

            log.error(
                    "Order creation failed after Saga creation. OrderId={}",
                    savedOrder.getId(),
                    ex
            );

            if (reservationSuccessful) {

                log.warn(
                        "Reservation succeeded but a later operation failed. Starting compensation. OrderId={}",
                        savedOrder.getId()
                );

                compensateSingleOrder(
                        savedOrder.getId(),
                        reservation,
                        token,
                        ex
                );

            } else {

                log.error(
                        "Stock reservation failed. No confirmed reservation to compensate. OrderId={}",
                        savedOrder.getId(),
                        ex
                );

                sagaTrackingService.recordFailure(
                        savedOrder.getId(),
                        ex.getMessage()
                );
            }

            throw ex;
        }
    }

    @Override
    @Transactional
    public OrderResponse createOrderFromCart(Jwt jwt) {

        if (jwt == null) {
            throw new OrderServiceException(
                    "Authentication is required",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String customerEmail = jwt.getSubject();

        log.info(
                "Creating cart order. Customer={}",
                customerEmail
        );

        if (customerEmail == null || customerEmail.isBlank()) {
            throw new OrderServiceException(
                    "Customer email is missing from JWT",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String token = "Bearer " + jwt.getTokenValue();

        String deliveryAddress = getDeliveryAddress(token);

        if (deliveryAddress.isBlank()) {
            throw new OrderServiceException(
                    "Please update your delivery address in your profile",
                    HttpStatus.BAD_REQUEST
            );
        }

        Cart cart = cartRepository.findByCustomerEmail(customerEmail)
                .orElseThrow(() ->
                        new OrderServiceException(
                                "Cart not found",
                                HttpStatus.NOT_FOUND
                        )
                );

        List<CartItem> cartItems =
                cartItemRepository.findByCartId(cart.getId());

        if (cartItems.isEmpty()) {
            throw new OrderServiceException(
                    "Your cart is empty",
                    HttpStatus.BAD_REQUEST
            );
        }

        log.info(
                "Cart retrieved. CartId={}, ItemCount={}",
                cart.getId(),
                cartItems.size()
        );

        Order order = Order.builder()
                .customerEmail(customerEmail)
                .deliveryAddress(deliveryAddress)
                .status(OrderStatus.PENDING_PAYMENT)
                .orderDate(LocalDateTime.now())
                .items(new ArrayList<>())
                .build();

        double totalAmount = 0.0;

        for (CartItem cartItem : cartItems) {

            if (cartItem.getQuantity() == null ||
                    cartItem.getQuantity() <= 0) {
                throw new OrderServiceException(
                        "Invalid quantity for plant: " + cartItem.getPlantId(),
                        HttpStatus.BAD_REQUEST
                );
            }

            PlantResponse plant = orderClientService.getProductById(
                    token,
                    cartItem.getPlantId()
            );

            if (plant == null) {
                throw new OrderServiceException(
                        "Plant not found: " + cartItem.getPlantId(),
                        HttpStatus.NOT_FOUND
                );
            }

            if (plant.getPrice() == null || plant.getPrice() < 0) {
                throw new OrderServiceException(
                        "Invalid price for plant: " + plant.getId(),
                        HttpStatus.BAD_REQUEST
                );
            }

            if (plant.getStock() == null ||
                    plant.getStock() < cartItem.getQuantity()) {
                throw new OrderServiceException(
                        "Insufficient stock for plant: " + plant.getPlantName(),
                        HttpStatus.CONFLICT
                );
            }

            double subtotal =
                    plant.getPrice() * cartItem.getQuantity();

            OrderItem orderItem = OrderItem.builder()
                    .order(order)
                    .plantId(plant.getId())
                    .plantName(plant.getPlantName())
                    .imageUrl(plant.getImageUrl())
                    .unitPrice(plant.getPrice())
                    .quantity(cartItem.getQuantity())
                    .subtotal(subtotal)
                    .build();

            order.getItems().add(orderItem);
            totalAmount += subtotal;
        }

        order.setTotalAmount(totalAmount);
        
        Order savedOrder =
                orderSagaPersistenceService.saveOrderAndCreateSaga(order);

        log.info(
                "Cart order and Saga created. OrderId={}, ItemCount={}, TotalAmount={}",
                savedOrder.getId(),
                savedOrder.getItems().size(),
                savedOrder.getTotalAmount()
        );

        List<ReservationRequest> successfulReservations =
                new ArrayList<>();

        try {

            for (OrderItem item : savedOrder.getItems()) {

                ReservationRequest reservation = buildReservation(
                        savedOrder.getId(),
                        item.getPlantId(),
                        item.getQuantity()
                );

                reserve(reservation, token);

                successfulReservations.add(reservation);

                log.info(
                        "Cart item reserved. OrderId={}, PlantId={}, Quantity={}",
                        savedOrder.getId(),
                        item.getPlantId(),
                        item.getQuantity()
                );
            }

            sagaTrackingService.updateStatus(
                    savedOrder.getId(),
                    SagaStatus.STOCK_RESERVED
            );

            log.info(
                    "Saga moved to STOCK_RESERVED. OrderId={}",
                    savedOrder.getId()
            );

            sagaTrackingService.updateStatus(
                    savedOrder.getId(),
                    SagaStatus.PAYMENT_PENDING
            );

            log.info(
                    "Cart order moved to PAYMENT_PENDING. OrderId={}",
                    savedOrder.getId()
            );

            return mapper.toResponse(savedOrder);

        } catch (RuntimeException ex) {

            log.error(
                    "Cart order creation failed. OrderId={}",
                    savedOrder.getId(),
                    ex
            );

            compensateCartOrder(
                    savedOrder.getId(),
                    successfulReservations,
                    token,
                    ex
            );

            throw ex;
        }
    }

    @Override
    @Transactional
    public OrderResponse confirmOrder(Long orderId, Jwt jwt) {

        if (orderId == null) {
            throw new OrderServiceException(
                    "Order ID cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (jwt == null) {
            throw new OrderServiceException(
                    "Authentication is required",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String customerEmail = jwt.getSubject();

        log.info(
                "Confirming order after payment. OrderId={}, Customer={}",
                orderId,
                customerEmail
        );

        if (customerEmail == null || customerEmail.isBlank()) {
            throw new OrderServiceException(
                    "Customer email is missing from JWT",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String token = "Bearer " + jwt.getTokenValue();

        Order order = repo.findWithItemsById(orderId)
                .orElseThrow(() ->
                        new OrderServiceException(
                                "Order not found",
                                HttpStatus.NOT_FOUND
                        )
                );

        if (!order.getCustomerEmail().equals(customerEmail)) {
            throw new OrderServiceException(
                    "You are not authorized to confirm this order",
                    HttpStatus.FORBIDDEN
            );
        }

        if (order.getStatus() == OrderStatus.CONFIRMED) {

            log.info(
                    "Order already CONFIRMED. Scheduling tracking creation. OrderId={}",
                    orderId
            );

            scheduleTrackingCreation(order);

            return mapper.toResponse(order);
        }

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new OrderServiceException(
                    "Order is not awaiting payment",
                    HttpStatus.CONFLICT
            );
        }

        List<ReservationRequest> reservations =
                getOrderReservations(order);

        log.info(
                "Confirming {} stock reservation(s). OrderId={}",
                reservations.size(),
                orderId
        );

        for (ReservationRequest reservation : reservations) {

            orderClientService.confirmReservation(
                    internalServiceSecret,
                    reservation
            );

            log.info(
                    "Stock reservation confirmed. OrderId={}, PlantId={}, Quantity={}",
                    reservation.getOrderId(),
                    reservation.getPlantId(),
                    reservation.getQuantity()
            );
        }

        order.setStatus(OrderStatus.CONFIRMED);

        Order confirmedOrder = repo.save(order);

        log.info(
                "Order status changed to CONFIRMED. OrderId={}",
                orderId
        );

        sagaTrackingService.updateStatus(
                orderId,
                SagaStatus.COMPLETED
        );

        log.info(
                "Saga completed successfully. OrderId={}",
                orderId
        );

        scheduleTrackingCreation(confirmedOrder);

        return mapper.toResponse(confirmedOrder);
    }

    private void scheduleTrackingCreation(Order order) {

        Long orderId = order.getId();
        String deliveryAddress = order.getDeliveryAddress();

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {

                        try {
                            CreateTrackingRequest request =
                                    new CreateTrackingRequest();

                            request.setOrderId(orderId);
                            request.setDeliveryAddress(deliveryAddress);

                            orderClientService.createTracking(
                                    internalServiceSecret,
                                    request
                            );

                            log.info(
                                    "Tracking creation requested for orderId={}",
                                    orderId
                            );

                        } catch (Exception e) {

                            log.error(
                                    "Failed to create tracking for orderId={}",
                                    orderId,
                                    e
                            );
                        }
                    }
                }
        );
    }

    @Override
    public OrderResponse getOrderById(Long id) {

        log.info("Fetching order by ID={}", id);

        if (id == null) {
            throw new OrderServiceException(
                    "Order ID cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        Order order = repo.findWithItemsById(id)
                .orElseThrow(() ->
                        new OrderServiceException(
                                "Order not found",
                                HttpStatus.NOT_FOUND
                        )
                );

        return mapper.toResponse(order);
    }

    @Override
    public List<OrderResponse> getAllOrders() {

        log.info("Fetching all orders");

        return mapper.toResponseList(repo.findAll());
    }

    @Override
    public List<OrderResponse> getOrdersByCustomer(String customerEmail) {

        log.info(
                "Fetching orders for customer={}",
                customerEmail
        );

        if (customerEmail == null || customerEmail.isBlank()) {
            throw new OrderServiceException(
                    "Customer email is required",
                    HttpStatus.BAD_REQUEST
            );
        }

        return mapper.toResponseList(
                repo.findByCustomerEmail(customerEmail)
        );
    }

    @Override
    @Transactional
    public void schedulePaymentFailureCompensation(Long orderId) {

        if (orderId == null) {
            throw new OrderServiceException(
                    "Order ID cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        log.warn(
                "Payment failure received. Scheduling compensation. OrderId={}",
                orderId
        );

        Order order = repo.findWithItemsById(orderId)
                .orElseThrow(() ->
                        new OrderServiceException(
                                "Order not found: " + orderId,
                                HttpStatus.NOT_FOUND
                        )
                );

        if (order.getStatus() == OrderStatus.CONFIRMED) {
            throw new OrderServiceException(
                    "Cannot compensate an order with successful confirmation",
                    HttpStatus.CONFLICT
            );
        }

        if (order.getStatus() == OrderStatus.CANCELLED) {

            log.info(
                    "Order already cancelled. Compensation skipped. OrderId={}",
                    orderId
            );

            return;
        }

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new OrderServiceException(
                    "Order is not awaiting payment. Current status: "
                            + order.getStatus(),
                    HttpStatus.CONFLICT
            );
        }

        sagaTrackingService.scheduleCompensation(
                orderId,
                "Payment failed. Automatic order compensation initiated."
        );

        log.info(
                "Payment failure compensation scheduled for orderId={}, SagaStatus={}",
                orderId,
                SagaStatus.COMPENSATING
        );
    }

    @Override
    @Transactional
    public OrderResponse cancelOrder(Long id, Jwt jwt) {

        if (id == null) {
            throw new OrderServiceException(
                    "Order ID cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (jwt == null) {
            throw new OrderServiceException(
                    "Authentication is required",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String customerEmail = jwt.getSubject();

        log.info(
                "Customer cancellation requested. OrderId={}, Customer={}",
                id,
                customerEmail
        );

        if (customerEmail == null || customerEmail.isBlank()) {
            throw new OrderServiceException(
                    "Customer email is missing from JWT",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String token = "Bearer " + jwt.getTokenValue();

        Order order = repo.findWithItemsById(id)
                .orElseThrow(() ->
                        new OrderServiceException(
                                "Order not found",
                                HttpStatus.NOT_FOUND
                        )
                );

        if (!order.getCustomerEmail().equals(customerEmail)) {
            throw new OrderServiceException(
                    "You are not authorized to cancel this order",
                    HttpStatus.FORBIDDEN
            );
        }

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new OrderServiceException(
                    "Order is already cancelled",
                    HttpStatus.CONFLICT
            );
        }

        boolean wasPaidOrder =
                order.getStatus() == OrderStatus.CONFIRMED;

        if (!wasPaidOrder
                && order.getStatus() != OrderStatus.PENDING_PAYMENT) {

            throw new OrderServiceException(
                    "This order cannot be cancelled",
                    HttpStatus.CONFLICT
            );
        }

        if (wasPaidOrder) {

            TrackingResponse tracking =
                    orderClientService.getTrackingByOrderId(token,id);

            if (tracking == null || tracking.getCurrentStatus() == null) {
                throw new OrderServiceException(
                        "Unable to verify the order delivery status",
                        HttpStatus.CONFLICT
                );
            }

            String trackingStatus = tracking.getCurrentStatus()
                    .trim()
                    .toUpperCase();

            Set<String> cancellableStatuses = Set.of(
                    "ORDER_PLACED",
                    "PROCESSING",
                    "PACKED",
                    "SHIPPED"
            );

            if (!cancellableStatuses.contains(trackingStatus)) {
                throw new OrderServiceException(
                        "Order cannot be cancelled at its current delivery stage: "
                                + trackingStatus,
                        HttpStatus.CONFLICT
                );
            }
        }

        List<ReservationRequest> reservations =
                getOrderReservations(order);

        log.info(
                "Processing cancellation for OrderId={}, PaidOrder={}",
                id,
                wasPaidOrder
        );

        if (wasPaidOrder) {

            for (ReservationRequest request : reservations) {

                orderClientService.restoreConfirmedReservation(
                        internalServiceSecret,
                        request
                );
            }

        } else {

            orderClientService.expirePayment(
                    id,
                    internalServiceSecret
            );

            sagaTrackingService.scheduleCompensation(
                    id,
                    "Customer cancelled the pending order"
            );

            compensateReservations(reservations, token);

            sagaTrackingService.updateStatus(
                    id,
                    SagaStatus.COMPENSATED
            );
        }

        if (wasPaidOrder) {

            UpdateTrackingRequest trackingRequest =
                    new UpdateTrackingRequest();

            trackingRequest.setStatus("CANCELLED");

            trackingRequest.setDescription(
                    "Order cancelled by customer"
            );

            orderClientService.updateTracking(
                    internalServiceSecret,
                    id,
                    trackingRequest
            );
        }

        order.setStatus(OrderStatus.CANCELLED);

        Order cancelledOrder = repo.save(order);

        log.info(
                "Order cancelled successfully. OrderId={}",
                id
        );

        OrderResponse response = mapper.toResponse(cancelledOrder);

        if (wasPaidOrder) {

            response.setCancellationMessage(
                    "Your order has been cancelled. Your refund will be credited "
                            + "to your original payment method within 4–7 working days."
            );

        } else {

            response.setCancellationMessage(
                    "Your order has been cancelled successfully."
            );
        }

        return response;
    }

    @Override
    public long getTotalOrders() {
        return repo.count();
    }

    @Override
    public long getPendingOrders() {
        return repo.countByStatus(OrderStatus.PENDING_PAYMENT);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersForAdmin(
            OrderStatus status,
            String search) {

        List<Order> orders;

        boolean hasSearch = search != null && !search.isBlank();

        if (status == null && !hasSearch) {

            orders = repo.findAllByOrderByOrderDateDesc();

        } else if (status != null && !hasSearch) {

            orders = repo.findByStatusOrderByOrderDateDesc(status);

        } else if (status == null) {

            orders = repo.findByCustomerEmailContainingIgnoreCaseOrderByOrderDateDesc(
                    search.trim()
            );

        } else {

            orders = repo.findByStatusAndCustomerEmailContainingIgnoreCaseOrderByOrderDateDesc(
                    status,
                    search.trim()
            );
        }

        log.info(
                "Admin order search completed. ResultCount={}",
                orders.size()
        );

        return mapper.toResponseList(orders);
    }

    private void compensateSingleOrder(
            Long orderId,
            ReservationRequest reservation,
            String token,
            RuntimeException originalException) {

        log.warn(
                "Starting single-order compensation. OrderId={}, Reason={}",
                orderId,
                originalException.getMessage()
        );

        try {

            sagaTrackingService.scheduleCompensation(
                    orderId,
                    originalException.getMessage()
            );

            release(reservation, token);

            log.info(
                    "Single-order stock released. OrderId={}, PlantId={}",
                    orderId,
                    reservation.getPlantId()
            );

            sagaTrackingService.updateStatus(
                    orderId,
                    SagaStatus.COMPENSATED
            );

            log.info(
                    "Single-order compensation completed. OrderId={}",
                    orderId
            );

        } catch (RuntimeException compensationException) {

            log.error(
                    "Single-order compensation failed. OrderId={}",
                    orderId,
                    compensationException
            );

            originalException.addSuppressed(compensationException);

            try {
                sagaTrackingService.recordFailure(
                        orderId,
                        compensationException.getMessage()
                );
            } catch (RuntimeException sagaException) {
                originalException.addSuppressed(sagaException);
            }
        }
    }

    private void compensateCartOrder(
            Long orderId,
            List<ReservationRequest> reservations,
            String token,
            RuntimeException originalException) {

        log.warn(
                "Starting cart-order compensation. OrderId={}, ReservationCount={}",
                orderId,
                reservations.size()
        );

        try {

            sagaTrackingService.scheduleCompensation(
                    orderId,
                    originalException.getMessage()
            );

            compensateReservations(reservations, token);

            sagaTrackingService.updateStatus(
                    orderId,
                    SagaStatus.COMPENSATED
            );

            log.info(
                    "Cart-order compensation completed. OrderId={}",
                    orderId
            );

        } catch (RuntimeException compensationException) {

            log.error(
                    "Cart-order compensation failed. OrderId={}",
                    orderId,
                    compensationException
            );

            originalException.addSuppressed(compensationException);

            try {
                sagaTrackingService.recordFailure(
                        orderId,
                        compensationException.getMessage()
                );
            } catch (RuntimeException sagaException) {
                originalException.addSuppressed(sagaException);
            }
        }
    }

    private ReservationRequest buildReservation(
            Long orderId,
            Long plantId,
            Integer quantity) {

        ReservationRequest request = new ReservationRequest();

        request.setOrderId(orderId);
        request.setPlantId(plantId);
        request.setQuantity(quantity);

        return request;
    }

    private void reserve(ReservationRequest request, String token) {

        log.info(
                "Calling Plant Service reservation API. OrderId={}, PlantId={}, Quantity={}",
                request.getOrderId(),
                request.getPlantId(),
                request.getQuantity()
        );

        log.info(
                "Internal service secret configured: {}",
                internalServiceSecret != null &&
                        !internalServiceSecret.isBlank()
        );

        try {

            orderClientService.reserveStock(
                    internalServiceSecret,
                    request
            );

            log.info(
                    "Plant Service reservation API completed successfully. OrderId={}",
                    request.getOrderId()
            );

        } catch (FeignException ex) {

            log.error(
                    "Plant Service returned HTTP {} for stock reservation. OrderId={}",
                    ex.status(),
                    request.getOrderId()
            );

            throw ex;
        }
    }

    private void release(ReservationRequest request, String token) {

        log.info(
                "Calling Plant Service release API. OrderId={}, PlantId={}, Quantity={}",
                request.getOrderId(),
                request.getPlantId(),
                request.getQuantity()
        );

        orderClientService.releaseReservation(
                internalServiceSecret,
                request
        );

        log.info(
                "Plant Service release API completed. OrderId={}, PlantId={}",
                request.getOrderId(),
                request.getPlantId()
        );
    }

    private void compensateReservations(
            List<ReservationRequest> reservations,
            String token) {

        RuntimeException compensationError = null;

        for (int i = reservations.size() - 1; i >= 0; i--) {

            try {

                log.info(
                        "Releasing reservation. OrderId={}, PlantId={}, Quantity={}",
                        reservations.get(i).getOrderId(),
                        reservations.get(i).getPlantId(),
                        reservations.get(i).getQuantity()
                );

                release(reservations.get(i), token);

                log.info(
                        "Reservation release successful. OrderId={}, PlantId={}",
                        reservations.get(i).getOrderId(),
                        reservations.get(i).getPlantId()
                );

            } catch (RuntimeException ex) {

                log.error(
                        "Reservation release failed. OrderId={}, PlantId={}",
                        reservations.get(i).getOrderId(),
                        reservations.get(i).getPlantId(),
                        ex
                );

                if (compensationError == null) {
                    compensationError = new OrderServiceException(
                            "One or more stock compensations failed",
                            HttpStatus.SERVICE_UNAVAILABLE
                    );
                }

                compensationError.addSuppressed(ex);
            }
        }

        if (compensationError != null) {
            throw compensationError;
        }
    }

    private List<ReservationRequest> getOrderReservations(Order order) {

        List<ReservationRequest> reservations = new ArrayList<>();

        if (order.getItems() != null && !order.getItems().isEmpty()) {

            for (OrderItem item : order.getItems()) {

                reservations.add(
                        buildReservation(
                                order.getId(),
                                item.getPlantId(),
                                item.getQuantity()
                        )
                );
            }

        } else {

            reservations.add(
                    buildReservation(
                            order.getId(),
                            order.getPlantId(),
                            order.getQuantity()
                    )
            );
        }

        return reservations;
    }

    private String getDeliveryAddress(String token) {

        UserProfileResponse profile =
                orderClientService.getMyProfile(token);

        if (profile == null) {
            throw new OrderServiceException(
                    "Unable to retrieve customer profile from Auth Service",
                    HttpStatus.BAD_GATEWAY
            );
        }

        return Stream.of(
                profile.getAddressLine1(),
                profile.getAddressLine2(),
                profile.getCity(),
                profile.getState(),
                profile.getPinCode(),
                profile.getCountry()
        )
        .filter(value -> value != null && !value.isBlank())
        .collect(Collectors.joining(", "));
    }

    @Override
    @Transactional
    public OrderResponse assignDeliveryAgent(
            Long orderId,
            Long deliveryAgentId,
            Jwt jwt) {

        log.info(
            "Processing delivery agent assignment for orderId: {}, agentId: {}",
            orderId,
            deliveryAgentId
        );

        if (jwt == null) {
            throw new OrderServiceException(
                "Authentication is required",
                HttpStatus.UNAUTHORIZED
            );
        }

        if (orderId == null || deliveryAgentId == null) {
            throw new OrderServiceException(
                "Order ID and delivery agent ID are required",
                HttpStatus.BAD_REQUEST
            );
        }

        Order order = repo.findWithItemsById(orderId)
            .orElseThrow(() -> new OrderServiceException(
                "Order not found",
                HttpStatus.NOT_FOUND
            ));

        String token = "Bearer " + jwt.getTokenValue();

        orderClientService.getDeliveryAgentById(
            token,
            deliveryAgentId
        );

        order.setDeliveryAgentId(deliveryAgentId);

        Order savedOrder = repo.save(order);

        log.info(
            "Delivery agent assigned successfully. OrderId: {}, AgentId: {}",
            orderId,
            deliveryAgentId
        );

        return mapper.toResponse(savedOrder);
    }


@Override
@Transactional(readOnly = true)
public List<OrderResponse> getOrdersForDeliveryAgent(Jwt jwt) {

    log.info("Retrieving orders for authenticated delivery agent");

    if (jwt == null) {
        throw new OrderServiceException(
            "Authentication is required",
            HttpStatus.UNAUTHORIZED
        );
    }

    String role = jwt.getClaimAsString("role");

    if (!"Delivery_Agent".equals(role)) {
        throw new OrderServiceException(
            "Only delivery agents can access assigned orders",
            HttpStatus.FORBIDDEN
        );
    }

    String token = "Bearer " + jwt.getTokenValue();

    UserProfileResponse profile =
        orderClientService.getMyProfile(token);

    if (profile == null || profile.getId() == null) {
        throw new OrderServiceException(
            "Unable to identify the delivery agent",
            HttpStatus.NOT_FOUND
        );
    }

    Long agentId = profile.getId();

    log.info(
        "Fetching assigned orders for delivery agent ID: {}",
        agentId
    );

    return repo.findByDeliveryAgentIdOrderByOrderDateDesc(agentId)
        .stream()
        .map(mapper::toResponse)
        .toList();
}

}
