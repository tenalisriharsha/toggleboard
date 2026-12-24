package com.toggleboard.api.security;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #8: {@code ApiKeyAuthFilter} authenticates every client-SDK
 * evaluation/stream request by comparing the submitted {@code X-API-Key}
 * against the stored environment key. {@link String#equals(Object)}
 * short-circuits on the first differing character, so using it here leaks,
 * via response timing, how many leading characters of a guessed key are
 * correct — a classic timing side-channel against a secret credential.
 *
 * <p>The fix is a runtime property (constant-time comparison) that can't be
 * asserted reliably with a wall-clock measurement in CI, so this test
 * encodes it the same way the issue itself was found: by inspecting the
 * comparison source for the vulnerable pattern and for a constant-time
 * replacement (e.g. {@link java.security.MessageDigest#isEqual}).
 */
class ApiKeyAuthFilterConstantTimeComparisonTest {

    @Test
    void doesNotCompareTheApiKeyWithVariableTimeStringEquals() throws IOException {
        String source = readFilterSource();

        assertThat(source)
                .as("ApiKeyAuthFilter must not authenticate the X-API-Key header with String.equals: "
                        + "it short-circuits on the first mismatching character and leaks via timing "
                        + "how many leading characters of a guessed key are correct")
                .doesNotContain(".apiKey().equals(apiKey)")
                .doesNotContain("apiKey.equals(environment.get().apiKey())")
                .doesNotContain("apiKey.equals(environmentApiKey)");
    }

    @Test
    void comparesTheApiKeyInConstantTime() throws IOException {
        String source = readFilterSource();

        assertThat(source)
                .as("ApiKeyAuthFilter must compare the stored API key against the submitted header in "
                        + "constant time, e.g. via java.security.MessageDigest.isEqual on byte arrays, so "
                        + "comparison time does not depend on where the first mismatch occurs")
                .contains("MessageDigest")
                .contains("isEqual");
    }

    private String readFilterSource() throws IOException {
        Path path = Path.of("src/main/java/com/toggleboard/api/security/ApiKeyAuthFilter.java");
        assertThat(path).as("ApiKeyAuthFilter.java source file").exists();
        return Files.readString(path);
    }
}
