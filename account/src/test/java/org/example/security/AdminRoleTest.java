package org.example.security;

import org.example.model.User;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminRoleTest {
    @Test
    void registeringAdminEmailDoesNotGrantAdminPrivileges() {
        var repository = mock(UserRepository.class);
        var config = new SecurityConfig();
        var encoder = config.passwordEncoder();
        when(repository.findByEmail("admin@example.com")).thenReturn(
                new User(1L, "Visitor", "admin@example.com", encoder.encode("visitor-password")));
        for (String configuredPassword : new String[]{"", "configured-admin-password"}) {
            var details = config.userDetailsService(repository, encoder, "admin@example.com", configuredPassword)
                    .loadUserByUsername("admin@example.com");
            assertFalse(details.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
        }
        when(repository.findByEmail("admin@example.com")).thenReturn(
                new User(1L, "Admin", "admin@example.com", encoder.encode("configured-admin-password")));
        var details = config.userDetailsService(repository, encoder, "admin@example.com", "configured-admin-password")
                .loadUserByUsername("admin@example.com");
        assertTrue(details.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }
}
