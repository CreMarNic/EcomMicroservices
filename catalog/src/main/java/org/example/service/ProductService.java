package org.example.service;

import org.example.dto.ProductDTO;
import org.example.exceptions.ResourceNotFoundException;
import org.example.model.Product;
import org.example.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<ProductDTO> getAllProducts() {
        List<Product> products = productRepository.findAll();
        List<ProductDTO> productDTOs = new ArrayList<>();

        for (Product product : products) {
            ProductDTO productDTO = toDTO(product);
            productDTOs.add(productDTO);
        }
        return productDTOs;
    }

    public ProductDTO getProductById(Long productId) {
        return toDTO(findProductById(productId));
    }

    public ProductDTO createProduct(Product product) {
        product.setId(null);
        return toDTO(productRepository.save(product));
    }

    public ProductDTO updateProduct(Product product, Long productId) {
        Product existingProduct = findProductById(productId);

        existingProduct.setName(product.getName());
        existingProduct.setDescription(product.getDescription());
        existingProduct.setPrice(product.getPrice());
        existingProduct.setStock(product.getStock());
        existingProduct.setImageUrl(product.getImageUrl());

        return toDTO(productRepository.save(existingProduct));
    }

    public void deleteProduct(Long productId) {
        Product product = findProductById(productId);
        productRepository.delete(product);
    }

    private Product findProductById(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
    }

    private ProductDTO toDTO(Product product) {
        return new ProductDTO(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStock(),
                product.getImageUrl()
        );
    }

}

