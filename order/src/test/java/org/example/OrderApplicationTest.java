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
    @MockitoBean org.example.service.CatalogClient catalog;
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
    void importsMissingCatalogProductAndPreservesIdAcrossCheckout() {
        when(catalog.getProduct(42L)).thenReturn(new Product(42L, "Catalog product", null,
                new BigDecimal("12.50"), 5, null));
        assertEquals(0, products.count());
        var cart = carts.addItem(1L, 42L, 2);
        assertEquals(42L, cart.getItems().getFirst().getProductId());
        assertEquals(0, new BigDecimal("25.00").compareTo(cart.getTotal()));
        orders.checkoutCart(1L);
        carts.addItem(1L, 42L, 1);
        assertEquals(3, products.findById(42L).orElseThrow().getStock());
        org.mockito.Mockito.verify(catalog, org.mockito.Mockito.times(1)).getProduct(42L);
    }

    @Test
    void missingCatalogProductDoesNotLeavePartialCart() {
        when(catalog.getProduct(42L)).thenThrow(
                new org.example.exceptions.ResourceNotFoundException("Product", "id", 42L));
        assertThrows(org.example.exceptions.ResourceNotFoundException.class,
                () -> carts.addItem(1L, 42L, 1));
        assertEquals(0, products.count());
        assertEquals(0, cartRepository.count());
        assertEquals(0, cartItems.count());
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
        Product product = products.save(new Product(42L, "Test product", null,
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
        Product product = products.save(new Product(42L, "Test product", null,
                new BigDecimal("12.50"), 1, null));
        carts.addItem(1L, product.getId(), 2);

        assertThrows(APIException.class, () -> orders.checkoutCart(1L));

        assertEquals(0, orderRepository.count());
        assertEquals(0, orderItems.count());
        assertEquals(1, products.findById(product.getId()).orElseThrow().getStock());
        assertEquals(1, carts.getCartByUserId(1L).getItems().size());
    }

    @Test
    void anotherAccountCannotReadDeleteOrCheckoutUsersOrders() {
        products.save(new Product(42L, "Test product", null, new BigDecimal("12.50"), 5, null));
        carts.addItem(1L, 42L, 1);
        var order = orders.checkoutCart(1L);
        when(accounts.getAuthenticatedUserId()).thenReturn(2L);
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> orders.getOrderById(order.getId())).getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> orders.deleteOrder(order.getId())).getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> orders.checkoutCart(1L)).getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> carts.removeItem(1L, 42L)).getStatusCode().value());
        assertEquals(1, orderRepository.count());
    }

    @Test
    void quantityChangesAndRemovalPersistAcrossRequests() {
        products.save(new Product(42L, "Test product", null, new BigDecimal("12.50"), 5, null));
        carts.addItem(1L, 42L, 1);
        carts.updateItemQuantity(1L, 42L, 3);
        assertEquals(0, new BigDecimal("37.50").compareTo(carts.getCartByUserId(1L).getTotal()));
        carts.removeItem(1L, 42L);
        assertTrue(carts.getCartByUserId(1L).getItems().isEmpty());
    }
}
