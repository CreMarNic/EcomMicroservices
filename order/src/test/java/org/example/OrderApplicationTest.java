package org.example;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import org.example.exceptions.APIException;
import org.example.model.Product;
import org.example.repository.*;
import org.example.service.CartService;
import org.example.service.OrderService;
import org.example.service.AccountClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@SpringBootTest
@Testcontainers
class OrderApplicationTest {
    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @MockitoBean AccountClient accounts;
    @Autowired CartService carts;
    @Autowired OrderService orders;
    @Autowired UserRepository users;
    @Autowired ProductRepository products;
    @Autowired CartRepository cartRepository;
    @Autowired CartItemRepository cartItems;
    @Autowired OrderRepository orderRepository;
    @Autowired OrderItemRepository orderItems;

    @BeforeEach
    void resetDatabase() {
        orderItems.deleteAll();
        orderRepository.deleteAll();
        cartItems.deleteAll();
        cartRepository.deleteAll();
        products.deleteAll();
        users.deleteAll();
        when(accounts.getAuthenticatedUserId()).thenReturn(1L);
    }

    @Test
    void firstCartRequestCreatesVerifiedUserReference() {
        var cart = carts.getCartByUserId(1L);
        assertEquals(1L, cart.getUserId());
        assertTrue(cart.getItems().isEmpty());
        assertTrue(users.existsById(1L));
        assertEquals(cart.getId(), carts.getCartByUserId(1L).getId());
        assertEquals(1, cartRepository.count());
    }

    @Test
    void firstOrderHistoryRequestReturnsEmptyList() {
        assertTrue(orders.getOrdersByUserId(1L).isEmpty());
        assertTrue(users.existsById(1L));
    }

    @Test
    void cannotCreateReferenceForAnotherAccount() {
        var error = assertThrows(ResponseStatusException.class, () -> carts.getCartByUserId(2L));
        assertEquals(403, error.getStatusCode().value());
        assertFalse(users.existsById(2L));
        assertEquals(0, cartRepository.count());
    }

    @Test
    void checkoutPersistsOrderAndClearsCart() {
        Product product = products.save(new Product(null, "Test product", null,
                new BigDecimal("12.50"), 5, null));
        carts.addItem(1L, product.getId(), 2);

        var order = orders.checkoutCart(1L);

        assertEquals(0, new BigDecimal("25.00").compareTo(order.getTotal()));
        assertEquals(1, orders.getOrderById(order.getId()).getItems().size());
        assertEquals(3, products.findById(product.getId()).orElseThrow().getStock());
        assertTrue(carts.getCartByUserId(1L).getItems().isEmpty());
    }

    @Test
    void insufficientStockRollsBackCheckout() {
        Product product = products.save(new Product(null, "Test product", null,
                new BigDecimal("12.50"), 1, null));
        carts.addItem(1L, product.getId(), 2);

        assertThrows(APIException.class, () -> orders.checkoutCart(1L));

        assertEquals(0, orderRepository.count());
        assertEquals(0, orderItems.count());
        assertEquals(1, products.findById(product.getId()).orElseThrow().getStock());
        assertEquals(1, carts.getCartByUserId(1L).getItems().size());
    }
}
