package ru.xorxrx.bankingapi.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.xorxrx.bankingapi.dto.request.LoginRequest;
import ru.xorxrx.bankingapi.dto.response.AuthResponse;
import ru.xorxrx.bankingapi.entity.User;
import ru.xorxrx.bankingapi.service.JwtService;

import java.util.Locale;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthController(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        Authentication authentication = authenticationManager.authenticate( // если не прошел проверку выбрасывает AuthenticationException
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        User user = (User) authentication.getPrincipal();
        String accessToken = jwtService.generateAccessToken(user);
        return ResponseEntity.ok(AuthResponse.bearer(accessToken));
    }
}
