package org.example.config;

import org.example.model.User;
import org.example.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;


@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seedAdminUser(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.username:admin@example.com}") String adminUsername,
            @Value("${app.admin.password:}") String adminPassword
    ) {
        return args -> {
            if (!StringUtils.hasText(adminPassword)) {
                return;
            }

            User existingAdmin = userRepository.findByEmail(adminUsername);

            if (existingAdmin != null) {
                existingAdmin.setName("Admin");
                existingAdmin.setPassword(passwordEncoder.encode(adminPassword));
                userRepository.save(existingAdmin);
                return;
            }

            userRepository.save(new User(
                    null,
                    "Admin",
                    adminUsername,
                    passwordEncoder.encode(adminPassword)
            ));
        };
    }
}

