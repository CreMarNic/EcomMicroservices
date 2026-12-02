package org.example.service;

import org.example.dto.CartDTO;
import org.example.dto.CartItemDTO;
import org.example.exceptions.APIException;
import org.example.exceptions.ResourceNotFoundException;
import org.example.model.Cart;
import org.example.model.CartItem;
import org.example.model.Product;
import org.example.model.User;
import org.example.repository.CartItemRepository;
import org.example.repository.CartRepository;
import org.example.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserReferenceService userReferences;
    private final CatalogClient catalog;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserReferenceService userReferences,
            CatalogClient catalog
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userReferences = userReferences;
        this.catalog = catalog;
    }

    public CartDTO getCartByUserId(Long userId) {
        Cart cart = getOrCreateCart(userId);
        return toDTO(cart);
    }

    public CartDTO addItem(Long userId, Long productId, Integer quantity) {
        validateQuantity(quantity);
        Cart cart = getOrCreateCart(userId);
        // Import a missing catalog product without resetting locally managed stock.
        Product product = productRepository.findById(productId)
                .orElseGet(() -> productRepository.save(catalog.getProduct(productId)));

        CartItem cartItem = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId);

        if (cartItem == null) {
            cartItem = new CartItem();
            cartItem.setCart(cart);
            cartItem.setProduct(product);
            cartItem.setQuantity(0);
        }

        cartItem.setQuantity(cartItem.getQuantity() + quantity);
        cartItemRepository.save(cartItem);

        return toDTO(cart);
    }

    public CartDTO updateItemQuantity(Long userId, Long productId, Integer quantity) {
        validateQuantity(quantity);
        Cart cart = getOrCreateCart(userId);
        CartItem cartItem = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId);

        if (cartItem == null) {
            throw new ResourceNotFoundException("Cart item", "productId", productId);
        }

        cartItem.setQuantity(quantity);
        cartItemRepository.save(cartItem);

        return toDTO(cart);
    }

    public CartDTO removeItem(Long userId, Long productId) {
        Cart cart = getOrCreateCart(userId);
        CartItem cartItem = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId);

        if (cartItem == null) {
            throw new ResourceNotFoundException("Cart item", "productId", productId);
        }

        cartItemRepository.delete(cartItem);
        return toDTO(cart);
    }

    public void clearCart(Long userId) {
        Cart cart = getOrCreateCart(userId);
        List<CartItem> cartItems = cartItemRepository.findByCartId(cart.getId());
        cartItemRepository.deleteAll(cartItems);
    }

    private Cart getOrCreateCart(Long userId) {
        User user = userReferences.getOrCreate(userId);
        Cart cart = cartRepository.findByUserId(userId);

        if (cart != null) {
            return cart;
        }

        return cartRepository.save(new Cart(null, user));
    }

    private Product getProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
    }

    private void validateQuantity(Integer quantity) {
        if (quantity == null || quantity < 1) {
            throw new APIException("Quantity must be at least 1");
        }
    }

    private CartDTO toDTO(Cart cart) {
        List<CartItemDTO> items = cartItemRepository.findByCartId(cart.getId()).stream()
                .sorted(java.util.Comparator.comparing(CartItem::getId))
                .map(this::toDTO)
                .toList();

        BigDecimal total = items.stream()
                .map(item -> item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartDTO(cart.getId(), cart.getUser().getId(), items, total);
    }

    private CartItemDTO toDTO(CartItem cartItem) {
        Long productId = cartItem.getProduct().getId();
        Product product = getProduct(productId);

        return new CartItemDTO(
                cartItem.getId(),
                product.getId(),
                product.getName(),
                product.getImageUrl(),
                cartItem.getQuantity(),
                product.getPrice()
        );
    }
}
