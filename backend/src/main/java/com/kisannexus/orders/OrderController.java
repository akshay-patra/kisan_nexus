package com.kisannexus.orders;

import com.kisannexus.security.AuthenticatedPrincipal;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderService.OrderResponse> placeOrder(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody OrderService.PlaceOrderRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.placeOrder(principal, request));
    }

    @GetMapping("/my")
    public ResponseEntity<List<OrderService.OrderResponse>> listMyOrders(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(orderService.listMyOrders(principal));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderService.OrderResponse> getOrder(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(orderService.getOrderForPrincipal(id, principal));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<OrderService.OrderResponse> transitionStatus(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody OrderService.OrderStatusTransitionRequest request
    ) {
        return ResponseEntity.ok(
                orderService.transitionStatus(id, request.nextStatus(), request.note(), principal)
        );
    }
}
