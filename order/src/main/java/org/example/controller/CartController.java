package org.example.controller;

import jakarta.validation.Valid;
import org.example.dto.AddCartItemRequest;
import org.example.dto.CartDTO;
import org.example.service.CartService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/{userId}/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ResponseEntity<CartDTO> getCart(@PathVariable Long userId) {
        return new ResponseEntity<>(cartService.getCartByUserId(userId), HttpStatus.OK);
    }

    @PostMapping("/items")
    public ResponseEntity<CartDTO> addItem(
            @PathVariable Long userId,
            @Valid @RequestBody AddCartItemRequest request
    ) {
        CartDTO cart = cartService.addItem(userId, request.getProductId(), request.getQuantity());
        return new ResponseEntity<>(cart, HttpStatus.CREATED);
    }

    @PutMapping("/items")
    public ResponseEntity<CartDTO> updateItem(
            @PathVariable Long userId,
            @Valid @RequestBody AddCartItemRequest request
    ) {
        return new ResponseEntity<>(
                cartService.updateItemQuantity(userId, request.getProductId(), request.getQuantity()),
                HttpStatus.OK
        );
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<CartDTO> removeItem(@PathVariable Long userId, @PathVariable Long productId) {
        return new ResponseEntity<>(cartService.removeItem(userId, productId), HttpStatus.OK);
    }

    @DeleteMapping
    public ResponseEntity<Void> clearCart(@PathVariable Long userId) {
        cartService.clearCart(userId);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
