package com.uka.shop.controller;

import com.uka.shop.dto.CreateProductRequest;
import com.uka.shop.entity.Product;
import com.uka.shop.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("v1/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping(path = "/create")
    public ResponseEntity<Product> createProduct(@Valid @RequestBody CreateProductRequest product) {
        Product createdProduct = productService.createProduct(product);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdProduct);
    }

    @GetMapping
    public ResponseEntity<List<Product>> getAllProducts() {

        List<Product> listOfProducts = productService.findAllProducts();
        return ResponseEntity.status(HttpStatus.OK).body(listOfProducts);
    }
}
