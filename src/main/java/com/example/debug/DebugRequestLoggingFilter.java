package com.example.debug;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;

public class DebugRequestLoggingFilter extends OncePerRequestFilter {

    private static final Path LOG_PATH = Path.of("debug-750f0c.log");

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        long ts = System.currentTimeMillis();
        String uri = request.getRequestURI();
        String method = request.getMethod();
        boolean hasAuthHeader = request.getHeader("Authorization") != null;

        log("pre", "H1", "request_in", Map.of(
                "method", method,
                "uri", uri,
                "hasAuthorizationHeader", hasAuthHeader
        ), ts);

        try {
            filterChain.doFilter(request, response);
        } finally {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            Map<String, Object> outData = new LinkedHashMap<>();
            outData.put("method", method);
            outData.put("uri", uri);
            outData.put("status", response.getStatus());
            outData.put("authPresent", a != null);
            outData.put("authName", a == null ? null : a.getName());
            outData.put("authIsAuthenticated", a != null && a.isAuthenticated());
            outData.put("authorities", a == null ? null : a.getAuthorities().toString());
            log("pre", "H2", "request_out", outData, System.currentTimeMillis());
        }
    }

    private static void log(String runId, String hypothesisId, String message, Map<String, Object> data, long ts) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sessionId", "750f0c");
            payload.put("runId", runId);
            payload.put("hypothesisId", hypothesisId);
            payload.put("timestamp", ts);
            payload.put("location", "DebugRequestLoggingFilter");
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
}

