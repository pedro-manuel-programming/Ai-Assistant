package com.example.harnness.Models.Llm.Providers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class ChatGptSessions {
    static final String RESOURCE = "https://api.openai.com/v1";
    private static final String ISSUER = "https://auth.openai.com";
    private static final String REGISTER = "dynamic_agent_client";
    private static final String PLAN = "chatgpt.tokens.use.direct";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final Map<String, Attempt> pending = new HashMap<>();
    private final Path directory;
    private final String redirect;
    private final ObjectMapper mapper;
    private final JwtDecoder decoder;
    private final RestClient auth;

    private record Attempt(long user, String nonce, String verifier, Session previous, Instant deadline) {}

    private record Session(
            String client, String subject, String email, String access, String refresh, String scope, long expires) {
        @Override
        public String toString() {
            return "[ChatGPT session]";
        }
    }

    public record Status(boolean connected, String email) {}

    @Autowired
    public ChatGptSessions(
            ObjectMapper mapper,
            @Value("${harnness.chatgpt.directory:${user.home}/.config/harnness/chatgpt}") Path directory,
            @Value("${harnness.chatgpt.port:${server.port:8080}}") int port) {
        this(mapper, directory, port, identityDecoder(), authClient());
    }

    private static JwtDecoder identityDecoder() {
        var decoder = NimbusJwtDecoder.withJwkSetUri(ISSUER + "/.well-known/jwks.json")
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }

    private static RestClient authClient() {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        return RestClient.builder().baseUrl(ISSUER).requestFactory(factory).build();
    }

    ChatGptSessions(ObjectMapper mapper, Path directory, int port, JwtDecoder decoder, RestClient auth) {
        this.mapper = mapper;
        this.directory = directory;
        this.redirect = "http://127.0.0.1:" + port + "/auth/chatgpt/callback";
        this.decoder = decoder;
        this.auth = auth;
    }

    private String hostId() throws IOException {
        Files.createDirectories(
                directory, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        Path host = directory.resolve("host-id");
        if (Files.notExists(host)) write(host, "urn:uuid:" + UUID.randomUUID());
        return Files.readString(host).trim();
    }

    private static String random() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public synchronized URI start(long user) throws IOException {
        String hostId = hostId();
        Session previous = read(user);
        String state = random(), nonce = random(), verifier = random();
        String challenge;
        try {
            challenge = Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(
                            MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        pending.values().removeIf(a -> a.user == user || !a.deadline.isAfter(Instant.now()));
        pending.put(
                state,
                new Attempt(user, nonce, verifier, previous, Instant.now().plusSeconds(600)));
        var url = UriComponentsBuilder.fromUriString(ISSUER + "/api/accounts/authorize")
                .queryParam("client_id", previous == null ? REGISTER : previous.client)
                .queryParam("ext_agent_host_id", hostId)
                .queryParam("response_type", "code")
                .queryParam("redirect_uri", redirect)
                .queryParam("resource", RESOURCE)
                .queryParam("scope", "openid profile email offline_access resource.invoke " + PLAN)
                .queryParam("state", state)
                .queryParam("nonce", nonce)
                .queryParam("code_challenge_method", "S256")
                .queryParam("code_challenge", challenge);
        if (previous == null) url.queryParam("agent_name_hint", "Harnness");
        return url.build().encode().toUri();
    }

    public synchronized void complete(String state, String code, String client, String error) {
        Attempt a = pending.remove(state);
        if (a == null || !a.deadline.isAfter(Instant.now()) || error != null || code == null || code.isBlank())
            throw invalid();
        if (a.previous != null) {
            if (client != null && !client.equals(a.previous.client)) throw invalid();
            client = a.previous.client;
        }
        if (client == null || client.isBlank() || REGISTER.equals(client)) throw invalid();
        JsonNode tokens = exchange(Map.of(
                "grant_type",
                "authorization_code",
                "client_id",
                client,
                "code",
                code,
                "code_verifier",
                a.verifier,
                "redirect_uri",
                redirect,
                "resource",
                RESOURCE));
        Jwt id;
        try {
            id = decoder.decode(required(tokens, "id_token"));
        } catch (JwtException e) {
            throw invalid();
        }
        if (id.getAudience() == null
                || !id.getAudience().contains(client)
                || id.getExpiresAt() == null
                || !id.getExpiresAt().isAfter(Instant.now())
                || !a.nonce.equals(id.getClaimAsString("nonce"))
                || id.getSubject() == null
                || id.getSubject().isBlank()
                || (a.previous != null && !a.previous.subject.equals(id.getSubject()))) throw invalid();
        save(a.user, new Session(client, id.getSubject(), id.getClaimAsString("email"), null, null, null, 0), tokens);
    }

    private JsonNode exchange(Map<String, String> fields) {
        var form = new LinkedMultiValueMap<String, String>();
        fields.forEach(form::add);
        try {
            return auth.post()
                    .uri("/api/accounts/oauth/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "ChatGPT token exchange failed. Reconnect ChatGPT.");
        }
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "ChatGPT sign-in was declined, invalid or expired.");
    }

    private static String required(JsonNode tokens, String key) {
        if (tokens == null || tokens.path(key).asString("").isBlank()) throw invalid();
        return tokens.path(key).asString();
    }

    private Session save(long user, Session old, JsonNode tokens) {
        String access = required(tokens, "access_token");
        String scope = tokens.path("scope").asString(old.scope);
        String refresh = tokens.path("refresh_token").asString(old.refresh);
        long seconds = tokens.path("expires_in").asLong(0);
        if (scope == null
                || !Arrays.asList(scope.split("\\s+")).containsAll(java.util.List.of(PLAN, "resource.invoke"))
                || refresh == null
                || refresh.isBlank()
                || seconds <= 0) throw invalid();
        Session next = new Session(
                old.client,
                old.subject,
                old.email,
                access,
                refresh,
                scope,
                Instant.now().getEpochSecond() + seconds);
        write(directory.resolve(user + ".json"), mapper.writeValueAsString(next));
        return next;
    }

    public synchronized Status status(long user) {
        Session s = read(user);
        return new Status(s != null && s.refresh != null, s == null ? null : s.email);
    }

    synchronized String access(long user) {
        Session s = read(user);
        if (s == null || s.refresh == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Connect ChatGPT first.");
        if (s.expires <= Instant.now().getEpochSecond() + 60) {
            s = save(
                    user,
                    s,
                    exchange(Map.of(
                            "grant_type",
                            "refresh_token",
                            "client_id",
                            s.client,
                            "refresh_token",
                            s.refresh,
                            "resource",
                            RESOURCE)));
        }
        return s.access;
    }

    public synchronized boolean logout(long user) {
        pending.values().removeIf(a -> a.user == user);
        Session s = read(user);
        if (s == null || s.refresh == null) return true;
        write(
                directory.resolve(user + ".json"),
                mapper.writeValueAsString(new Session(s.client, s.subject, s.email, null, null, null, 0)));
        var form = new LinkedMultiValueMap<String, String>();
        form.add("client_id", s.client);
        form.add("token", s.refresh);
        form.add("token_type_hint", "refresh_token");
        try {
            return auth.post()
                            .uri("/api/accounts/oauth/revoke")
                            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                            .body(form)
                            .retrieve()
                            .toBodilessEntity()
                            .getStatusCode()
                            .value()
                    == 200;
        } catch (RestClientException e) {
            return false;
        }
    }

    private Session read(long user) {
        Path file = directory.resolve(user + ".json");
        try {
            return Files.notExists(file) ? null : mapper.readValue(Files.readString(file), Session.class);
        } catch (IOException | tools.jackson.core.JacksonException e) {
            throw new IllegalStateException("Cannot read ChatGPT session");
        }
    }

    private void write(Path destination, String value) {
        try {
            Path tmp = Files.createTempFile(
                    directory,
                    "session",
                    ".tmp",
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            try {
                Files.writeString(tmp, value);
                Files.move(tmp, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(tmp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
