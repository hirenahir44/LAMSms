package com.jpl.jhajjar.lams.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TokenHasherTest {
    @Test
    void tokenHashesAreFixedLengthAndDoNotContainTheRawToken() {
        String rawToken = TokenHasher.createToken();
        String hash = TokenHasher.hash(rawToken);

        assertThat(hash).hasSize(43).isNotEqualTo(rawToken);
        assertThat(TokenHasher.hash(rawToken)).isEqualTo(hash);
    }
}
