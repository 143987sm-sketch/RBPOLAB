package com.example.controller;

import com.example.model.User;
import com.example.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UserService userService, PasswordEncoder passwordEncoder) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public User register(@RequestBody RegisterRequest body) {
        // #region agent log
        log("pre", "H3", "auth_register_enter", Map.of(
                "usernamePresent", body != null && body.username() != null && !body.username().isBlank(),
                "passwordPresent", body != null && body.password() != null && !body.password().isBlank()
        ));
        // #endregion
        if (body.username() == null || body.username().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "username is required");
        }
        if (body.password() == null || body.password().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "password is required");
        }
        validatePassword(body.password());
        if (userService.existsByUsername(body.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "username already exists");
        }
        String hash = passwordEncoder.encode(body.password());
        User created = userService.register(body.username(), hash);
        // #region agent log
        log("pre", "H5", "auth_register_created", Map.of(
                "createdUserId", created.getId(),
                "createdUsername", created.getUsername()
        ));
        // #endregion
        return created;
    }

    @GetMapping("/me")
    public MeResponse me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "not authenticated");
        }
        return new MeResponse(authentication.getName(), authentication.getAuthorities().toString());
    }

    // удобная точка, чтобы Postman мог получить CSRF токен (также придёт cookie XSRF-TOKEN)
    @GetMapping("/csrf")
    public CsrfToken csrf(CsrfToken token) {
        return token;
    }

    private void validatePassword(String password) {
        if (password.length() < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "password must be at least 8 characters");
        }
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        boolean hasSpecial = password.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch));
        if (!hasDigit || !hasSpecial) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "password must contain a digit and a special character");
        }
    }

    public record RegisterRequest(String username, String password) {
    }

    public record MeResponse(String username, String authorities) {
    }

    // #region agent log
    private static final Path LOG_PATH = Path.of("debug-750f0c.log");

    private static void log(String runId, String hypothesisId, String message, Map<String, Object> data) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sessionId", "750f0c");
            payload.put("runId", runId);
            payload.put("hypothesisId", hypothesisId);
            payload.put("timestamp", System.currentTimeMillis());
            payload.put("location", "AuthController");
            payload.put("message", message);
            payload.put("data", data);
            String json = toJson(payload) + "\n";
            Files.writeString(
                    LOG_PATH,
                    json,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (Exception ignored) {
        }
    }

    private static String toJson(Object v) {
        if (v == null) return "null";
        if (v instanceof String s) return "\"" + escape(s) + "\"";
        if (v instanceof Number || v instanceof Boolean) return v.toString();
        if (v instanceof Map<?, ?> m) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append(toJson(String.valueOf(e.getKey()))).append(':').append(toJson(e.getValue()));
            }
            return sb.append('}').toString();
        }
        return "\"" + escape(String.valueOf(v)) + "\"";
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
    // #endregion
}

