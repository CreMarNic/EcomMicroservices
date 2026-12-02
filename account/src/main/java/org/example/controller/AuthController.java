package org.example.controller;

import org.example.model.User;
import org.example.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;

    public AuthController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(Authentication authentication) {
        User user = userRepository.findByEmail(authentication.getName());
        Map<String, Object> response;

        if (user == null) {
            response = Map.of("username", authentication.getName());
        } else {
            response = Map.of(
                    "id", user.getId(),
                    "username", user.getEmail(),
                    "name", user.getName()
            );
        }

        response = new java.util.HashMap<>(response);
        response.put("roles", authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority()).toList());
        return ResponseEntity.ok(response);
    }
}
