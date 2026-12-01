package org.example.service;

import org.example.model.User;
import org.example.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserReferenceService {
    private final UserRepository users;
    private final AccountClient accounts;

    public UserReferenceService(UserRepository users, AccountClient accounts) {
        this.users = users;
        this.accounts = accounts;
    }

    @Transactional
    public User getOrCreate(Long userId) {
        if (!userId.equals(accounts.getAuthenticatedUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User does not match authenticated account");
        }
        // Account owns user details; order stores only the verified foreign reference.
        return users.findById(userId).orElseGet(() -> users.save(new User(userId)));
    }
}
