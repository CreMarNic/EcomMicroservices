package org.example;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import org.example.dto.ProductDTO;
import org.example.model.Product;
import org.example.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class CatalogApplicationTests {
    // Product CRUD behavior is tested as an authorized administrator.
    // RenderWebTest and AccountClientTest separately verify authorization rejection.
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    org.example.service.AccountClient accounts;
    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private ProductRepository repository;

    @Autowired
    @Qualifier("seedProducts")
    private CommandLineRunner seeder;

    private RestClient client() {
        return RestClient.create("http://localhost:" + port + "/api");
    }

    @Test
    void startupSeedsCatalogAndRepeatedSeedingPreservesExistingProducts() throws Exception {
        ProductDTO[] products = client().get().uri("/public/products")
                .retrieve().body(ProductDTO[].class);
        assertNotNull(products);
        assertEquals(42, products.length);
        Product socks = repository.findAll().stream()
                .filter(product -> product.getName().equals("Black and Gray Athletic Cotton Socks - 6 Pairs"))
                .findFirst().orElseThrow();
        assertEquals(new BigDecimal("10.90"), socks.getPrice());
        socks.setStock(7);
        repository.save(socks);
        try {
            seeder.run();
            assertEquals(42, repository.count());
            assertEquals(7, repository.findById(socks.getId()).orElseThrow().getStock());
        } finally {
            socks.setStock(50);
            repository.save(socks);
        }
    }

    @Test
    void apiSupportsCreateReadUpdateDeleteAndReturnsNotFound() {
        Product request = new Product(999L, "Integration test product", "Test description",
                new BigDecimal("12.34"), 3, null);
        var created = client().post().uri("/admin/products").body(request)
                .retrieve().toEntity(ProductDTO.class);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        Long id = created.getBody().getId();
        assertNotEquals(999L, id);
        try {
            ProductDTO fetched = client().get().uri("/public/products/{id}", id)
                    .retrieve().body(ProductDTO.class);
            assertEquals(request.getName(), fetched.getName());
            request.setStock(9);
            ProductDTO updated = client().put().uri("/admin/products/{id}", id)
                    .body(request).retrieve().body(ProductDTO.class);
            assertEquals(9, updated.getStock());
        } finally {
            assertEquals(HttpStatus.NO_CONTENT, client().delete().uri("/admin/products/{id}", id)
                    .retrieve().toBodilessEntity().getStatusCode());
        }
        var missing = assertThrows(HttpClientErrorException.class,
                () -> client().get().uri("/public/products/{id}", id).retrieve().toBodilessEntity());
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
    }

    @Test
    void apiRejectsInvalidProductValues() {
        for (Product invalid : new Product[] {
                new Product(null, " ", null, BigDecimal.ONE, 1, null),
                new Product(null, "Negative price", null, new BigDecimal("-1"), 1, null),
                new Product(null, "Missing stock", null, BigDecimal.ONE, null, null),
                new Product(null, "Negative stock", null, BigDecimal.ONE, -1, null)
        }) {
            var failure = assertThrows(HttpClientErrorException.class,
                    () -> client().post().uri("/admin/products").body(invalid).retrieve().toBodilessEntity());
            assertEquals(HttpStatus.BAD_REQUEST, failure.getStatusCode());
        }
    }
}
