package com.uka.shop.service;

import com.uka.shop.dto.CreateProductRequest;
import com.uka.shop.entity.Product;
import com.uka.shop.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public Product createProduct(CreateProductRequest request) {
        Product product = new Product(request.name(), request.price(), request.stock());
        return productRepository.save(product);

    }

    public List<Product> findAllProducts() {
        return productRepository.findAll();
    }
}
