package com.uka.shop.controller;

import com.uka.shop.dto.PlaceOrderRequest;
import com.uka.shop.entity.ShopOrder;
import com.uka.shop.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("v1/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/create")
    public ResponseEntity<ShopOrder> createOrder(@Valid @RequestBody PlaceOrderRequest request) {

        ShopOrder createdOrder = orderService.placeOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdOrder);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<ShopOrder> getOrderById(@PathVariable Long orderId) {
        ShopOrder order = orderService.getOrderById(orderId);
        return ResponseEntity.ok(order);
    }

    @GetMapping
    public ResponseEntity<List<ShopOrder>> getAllOrder() {
        List<ShopOrder> orders = orderService.getAllOrders();
        return ResponseEntity.ok(orders);
    }

    @PatchMapping("/{orderId}/cancel")
    public ResponseEntity<ShopOrder> cancelOrder(@PathVariable Long orderId){
        ShopOrder order = orderService.cancelOrder(orderId);
        return ResponseEntity.ok(order);
    }
}
