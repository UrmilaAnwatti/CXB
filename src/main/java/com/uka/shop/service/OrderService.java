package com.uka.shop.service;

import com.uka.shop.dto.PlaceOrderRequest;
import com.uka.shop.entity.Product;
import com.uka.shop.entity.ShopOrder;
import com.uka.shop.exception.OrderNotFoundException;
import com.uka.shop.exception.ProductNotFoundException;
import com.uka.shop.repository.OrderRepository;
import com.uka.shop.repository.ProductRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;


    public OrderService(OrderRepository orderRepository, ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public ShopOrder placeOrder(PlaceOrderRequest request) {

        // Step 1: Retrieve product
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ProductNotFoundException("Product not found"));

        // Step 2: Check stock availability
        product.reserve(request.quantity());

        // Step 3: Calculate totalAmount
        BigDecimal totalAmount = product.getPrice().multiply(BigDecimal.valueOf(request.quantity()));

        // Step 4: Create and save order
        ShopOrder order = new ShopOrder(request.customerId(), request.productId(), request.quantity(), totalAmount);
        return orderRepository.save(order);
    }

    @Transactional
    public void testRollback(Long productId, int quantity) {

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found " + String.valueOf(productId)));

        System.out.println("Stock before: " + product.getStock());

        product.reserve(quantity);

        System.out.println("Stock after: " + product.getStock());

        // Force Hibernate to execute pending SQL
        productRepository.flush();

        // Simulate failure
        throw new RuntimeException("Simulated payment failure");
    }

    @Transactional(readOnly = true)
    public ShopOrder getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException("Order not found"));
    }

    @Transactional(readOnly = true)
    public List<ShopOrder> getAllOrders() {
        return orderRepository.findAll();
    }

    @Transactional
    public ShopOrder cancelOrder(Long orderId) {
        ShopOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException("Order not found"));

        Product product = productRepository.findById(order.getProductId())
                .orElseThrow(() -> new ProductNotFoundException("Product not found"));

        product.restoreStock(order.getQuantity());
        order.cancel();
        return order;
    }
}
