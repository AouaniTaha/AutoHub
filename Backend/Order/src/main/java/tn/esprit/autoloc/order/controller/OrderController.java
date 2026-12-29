package tn.esprit.autoloc.order.controller;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.order.domain.entity.Order;
import tn.esprit.autoloc.order.domain.entity.OrderAsyncAuditLog;
import tn.esprit.autoloc.order.dto.*;
import tn.esprit.autoloc.order.messaging.event.PaymentStatusEvent;
import tn.esprit.autoloc.order.repository.OrderAsyncAuditLogRepository;
import tn.esprit.autoloc.order.service.OrderOrchestrationService;
import tn.esprit.autoloc.order.service.OrderService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private static final String TAG_CRUD = "1. Orders - CRUD";
    private static final String TAG_SYNC = "2. Orders - Sync & Saga (OpenFeign)";
    private static final String TAG_ASYNC = "3. Orders - Async Events (RabbitMQ)";

    private final OrderService orderService;
    private final OrderOrchestrationService orchestrationService;
    private final OrderAsyncAuditLogRepository auditLogRepository;

    // ==================== 1. CRUD ====================

    @Operation(tags = TAG_CRUD, summary = "List all orders")
    @GetMapping
    public ResponseEntity<List<Order>> getAllOrders() {
        return ResponseEntity.ok(orderService.getAllOrders());
    }

    @Operation(tags = TAG_CRUD, summary = "Get an order by ID")
    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    @Operation(tags = TAG_CRUD, summary = "List orders by buyer UUID")
    @GetMapping("/buyer/{buyerId}")
    public ResponseEntity<List<Order>> getOrdersByBuyerId(@PathVariable UUID buyerId) {
        return ResponseEntity.ok(orderService.getOrdersByBuyerId(buyerId));
    }

    @Operation(tags = TAG_CRUD, summary = "Create a basic order (PENDING)")
    @PostMapping
    public ResponseEntity<Order> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createOrder(request));
    }

    @Operation(tags = TAG_CRUD, summary = "Update an order and recalculate total")
    @PutMapping("/{id}")
    public ResponseEntity<Order> updateOrder(@PathVariable Long id,
                                             @Valid @RequestBody CreateOrderRequest request) {
        return ResponseEntity.ok(orderService.updateOrder(id, request));
    }

    @Operation(tags = TAG_CRUD, summary = "Update order status and append statusHistory")
    @PatchMapping("/{id}/status")
    public ResponseEntity<Order> updateOrderStatus(@PathVariable Long id,
                                                   @Valid @RequestBody UpdateOrderStatusRequest request) {
        return ResponseEntity.ok(orderService.updateOrderStatus(id, request.getStatus()));
    }

    @Operation(tags = TAG_CRUD, summary = "Delete an order")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteOrder(@PathVariable Long id) {
        orderService.deleteOrder(id);
        return ResponseEntity.noContent().build();
    }

    // ==================== 2. SYNC & SAGA (OPENFEIGN) ====================

    @Operation(tags = TAG_SYNC, summary = "[Sync 1-MS: USER] Buyer profile + order analytics summary")
    @GetMapping("/buyer/{buyerId}/summary")
    public ResponseEntity<BuyerOrderSummaryResponse> getBuyerOrderSummary(@PathVariable UUID buyerId) {
        return ResponseEntity.ok(orchestrationService.getBuyerOrderSummary(buyerId));
    }

    @Operation(tags = TAG_SYNC, summary = "[Sync 3-MS: USER + LISTINGS + PAYMENT] Full Saga checkout (+ publishes order.paid / order.cancelled)")
    @PostMapping("/checkout")
    public ResponseEntity<CheckoutOrderResponse> checkout(@Valid @RequestBody CheckoutOrderRequest request) {
        CheckoutOrderResponse response = orchestrationService.checkout(request);
        HttpStatus status = switch (response.getSagaOutcome()) {
            case "COMPLETED" -> HttpStatus.CREATED;
            case "PAYMENT_PENDING" -> HttpStatus.ACCEPTED;
            default -> HttpStatus.PAYMENT_REQUIRED;
        };
        return ResponseEntity.status(status).body(response);
    }

    @Operation(tags = TAG_SYNC, summary = "[Sync 2-MS: LISTINGS + PAYMENT] Cancel order with stock release & refund (+ publishes order.cancelled)")
    @PostMapping("/{id}/cancel-full")
    public ResponseEntity<CancelOrderResponse> cancelOrderFull(@PathVariable Long id,
                                                               @Valid @RequestBody CancelOrderRequest request) {
        return ResponseEntity.ok(orchestrationService.cancelOrderWithCompensation(id, request.getReason()));
    }

    @Operation(tags = TAG_SYNC, summary = "[Sync Callback: PAYMENT -> ORDER] Apply payment status (PENDING, SUCCESS, PAID, REFUNDED) to statusHistory")
    @PostMapping("/{id}/payment-status")
    public ResponseEntity<Order> updatePaymentStatus(@PathVariable Long id,
                                                     @RequestBody PaymentStatusEvent event) {
        return ResponseEntity.ok(orchestrationService.applyPaymentStatusUpdate(
                id, event.getStatus(), event.getFailureReason()));
    }

    // ==================== 3. ASYNC EVENTS (RABBITMQ) ====================

    @Operation(tags = TAG_ASYNC, summary = "[Async: OrderDelivered] Mark order delivered & publish order.delivered event")
    @PostMapping("/{id}/deliver")
    public ResponseEntity<Order> deliverOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orchestrationService.markOrderDelivered(id));
    }

    @Operation(tags = TAG_ASYNC, summary = "View processed RabbitMQ async events audit log")
    @GetMapping("/async-audit")
    public ResponseEntity<List<OrderAsyncAuditLog>> getAsyncAuditLogs() {
        return ResponseEntity.ok(auditLogRepository.findAllByOrderByReceivedAtDesc());
    }
}
