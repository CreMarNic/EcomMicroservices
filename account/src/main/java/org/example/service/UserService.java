package org.example.service;

import org.example.dto.UserCreateRequest;
import org.example.dto.UserResponse;
import org.example.exceptions.APIException;
import org.example.exceptions.ResourceNotFoundException;
import org.example.model.User;
import org.example.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public UserResponse getUserById(Long userId) {
        return toResponse(findUserById(userId));
    }

    public UserResponse createUser(UserCreateRequest request) {
        User userWithSameEmail = userRepository.findByEmail(request.getEmail());

        if (userWithSameEmail != null) {
            throw new APIException("User with email " + request.getEmail() + " already exists");
        }

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        return toResponse(userRepository.save(user));
    }

    public UserResponse updateUser(UserCreateRequest request, Long userId) {
        User existingUser = findUserById(userId);
        User userWithSameEmail = userRepository.findByEmail(request.getEmail());

        if (userWithSameEmail != null && !userWithSameEmail.getId().equals(userId)) {
            throw new APIException("User with email " + request.getEmail() + " already exists");
        }

        existingUser.setName(request.getName());
        existingUser.setEmail(request.getEmail());
        existingUser.setPassword(passwordEncoder.encode(request.getPassword()));

        return toResponse(userRepository.save(existingUser));
    }

    public void deleteUser(Long userId) {
        User user = findUserById(userId);
        userRepository.delete(user);
    }

    private User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }
}

