package com.uka.shop.entity;

import com.uka.shop.exception.InsufficientStockException;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int stock;

    @Version
    private long version;

    protected Product() {
    }

    public Product(String name, BigDecimal price, int quantity) {
        this.name = name;
        this.price = price;
        this.stock = quantity;
    }

    public Long getId() {
        return id;
    }

    public String getName(){
        return name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getStock() {
        return stock;
    }

    public void reserve(int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be positive");
        if (this.stock < quantity) throw new InsufficientStockException("Insufficient stock");
        this.stock -= quantity;
    }

    public void restoreStock(int quantity ){
        if(quantity<=0){
            throw new IllegalArgumentException("Quantity must be positive");
        }

        this.stock += quantity;

    }
}
