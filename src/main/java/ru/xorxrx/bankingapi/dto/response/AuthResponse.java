package ru.xorxrx.bankingapi.dto.response;

public record AuthResponse(
        String accessToken,
        String TokenType
) {
    public static AuthResponse bearer(String accessToken) {
        return new AuthResponse(accessToken, "Bearer");
    }
}
