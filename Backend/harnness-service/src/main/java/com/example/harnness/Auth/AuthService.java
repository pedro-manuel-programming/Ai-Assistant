package com.example.harnness.Auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.harnness.User.User;
import com.example.harnness.User.UserRepo;
import com.example.harnness.User.UserService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(15);
    private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(30);

    private final UserRepo userRepo;
    private final UserService userService;
    private final RefreshTokenRepo refreshTokenRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    @Qualifier("googleJwtDecoder")
    private final JwtDecoder googleJwtDecoder;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public AuthDtos.TokenResponse register(AuthDtos.RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepo.findByEmail(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        User saved = userService.create(user);
        return issueTokens(saved);
    }

    @Transactional
    public AuthDtos.TokenResponse login(AuthDtos.LoginRequest request) {
        User user = userRepo.findByEmail(normalizeEmail(request.email()))
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }
        return issueTokens(user);
    }

    @Transactional
    public AuthDtos.TokenResponse refresh(AuthDtos.RefreshRequest request) {
        RefreshToken existing = refreshTokenRepo.findByTokenHash(hash(request.refreshToken()))
                .filter(token -> !token.isRevoked() && token.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));
        existing.setRevoked(true);
        refreshTokenRepo.save(existing);
        return issueTokens(existing.getUser());
    }

    @Transactional
    public AuthDtos.TokenResponse loginWithGoogle(String credential) {
        Jwt google;
        try {
            google = googleJwtDecoder.decode(credential);
        } catch (JwtException exception) {
            log.warn("Google ID token rejected: {}", exception.getMessage());
            throw new BadCredentialsException("Invalid Google ID token", exception);
        }
        Boolean emailVerified = google.getClaim("email_verified");
        String email = google.getClaimAsString("email");
        if (!Boolean.TRUE.equals(emailVerified) || email == null || email.isBlank()) {
            throw new BadCredentialsException("Google email is not verified");
        }
        String subject = google.getSubject();
        if (subject == null || subject.isBlank()) {
            throw new BadCredentialsException("Missing Google account identifier");
        }
        User user = userRepo.findByEmail(normalizeEmail(email)).orElseGet(() -> {
            User created = new User();
            created.setEmail(normalizeEmail(email));
            created.setGoogleSubject(subject);
            return userService.create(created);
        });
        if (user.getGoogleSubject() == null) {
            user.setGoogleSubject(subject);
            userRepo.save(user);
        } else if (!subject.equals(user.getGoogleSubject())) {
            throw new BadCredentialsException("Google account does not match the linked identity");
        }
        return issueTokens(user);
    }

    private AuthDtos.TokenResponse issueTokens(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("harnness-service")
                .issuedAt(now)
                .expiresAt(now.plus(ACCESS_TOKEN_TTL))
                .subject(String.valueOf(user.getId()))
                .claim("email", user.getEmail())
                .build();
        String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        byte[] bytes = new byte[64];
        secureRandom.nextBytes(bytes);
        String refreshTokenValue = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setTokenHash(hash(refreshTokenValue));
        refreshToken.setUser(user);
        refreshToken.setExpiresAt(now.plus(REFRESH_TOKEN_TTL));
        refreshTokenRepo.save(refreshToken);
        return new AuthDtos.TokenResponse("Bearer", accessToken, refreshTokenValue, ACCESS_TOKEN_TTL.toSeconds());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to hash refresh token", exception);
        }
    }
}
