
package com.example.ecommerce.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class PasswordConfigTest {

    @Test
    void shouldEncodeAndVerifyPassword() {

        BCryptPasswordEncoder encoder =
                new BCryptPasswordEncoder();

        String rawPassword = "MyPassword123";

        String encodedPassword =
                encoder.encode(rawPassword);

        // Hash must differ from original password
        assertNotEquals(rawPassword, encodedPassword);

        // Correct password should match
        assertTrue(
                encoder.matches(rawPassword, encodedPassword)
        );

        // Incorrect password should not match
        assertFalse(
                encoder.matches("WrongPassword", encodedPassword)
        );
    }
}
