package com.jpl.jhajjar.lams.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {
    private final PasswordHasher passwordHasher = new PasswordHasher();

    @Test
    void passwordHashUsesUniqueSaltAndVerifiesOnlyTheOriginalPassword() {
        String firstHash = passwordHasher.hash("correct horse battery staple");
        String secondHash = passwordHasher.hash("correct horse battery staple");

        assertThat(firstHash).isNotEqualTo(secondHash);
        assertThat(passwordHasher.matches("correct horse battery staple", firstHash)).isTrue();
        assertThat(passwordHasher.matches("incorrect password", firstHash)).isFalse();
    }
}
