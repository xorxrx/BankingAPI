package ru.xorxrx.bankingapi.controller;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.xorxrx.bankingapi.dto.request.LoginRequest;
import ru.xorxrx.bankingapi.dto.request.RegisterRequest;
import ru.xorxrx.bankingapi.dto.response.AuthResponse;
import ru.xorxrx.bankingapi.entity.User;
import ru.xorxrx.bankingapi.service.JwtService;
import ru.xorxrx.bankingapi.service.UserService;

import java.util.Locale;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserService userService;

    @Autowired
    public AuthController(AuthenticationManager authenticationManager, JwtService jwtService, UserService userService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userService = userService;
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

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.createUser(
                request.fullName(),
                request.password(),
                request.email()
        );
        String accessToken = jwtService.generateAccessToken(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(AuthResponse.bearer(accessToken));
    }

}
