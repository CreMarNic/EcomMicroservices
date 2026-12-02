package org.example.service;

import org.example.model.Product;
import org.example.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CatalogClient {
    private final RestClient client;

    public CatalogClient(@Value("${app.catalog-url}") String catalogUrl) {
        client = RestClient.create(catalogUrl);
    }

    public Product getProduct(Long id) {
        try {
            Product product = client.get().uri("/api/public/products/{id}", id)
                    .retrieve().body(Product.class);
            if (product == null || !id.equals(product.getId()) || product.getName() == null
                    || product.getPrice() == null || product.getStock() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid catalog response");
            }
            return product;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                throw new ResourceNotFoundException("Product", "id", id);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Catalog request failed", exception);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalog unavailable", exception);
        }
    }
}
