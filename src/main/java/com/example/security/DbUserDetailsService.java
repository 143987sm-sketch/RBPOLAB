package com.example.security;

import com.example.model.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DbUserDetailsService implements UserDetailsService {

    @PersistenceContext
    private EntityManager em;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // #region agent log
        log("pre", "H4", "db_userdetails_load_start", Map.of(
                "username", username
        ));
        // #endregion
        List<User> users;
        try {
            users = em.createQuery("select u from User u where u.username = :username", User.class)
                    .setParameter("username", username)
                    .setMaxResults(1)
                    .getResultList();
        } catch (Exception ex) {
            try {
                @SuppressWarnings("unchecked")
                List<String> cols = em.createNativeQuery(
                                "select column_name from information_schema.columns where table_name = 'users' order by ordinal_position"
                        )
                        .getResultList();
                log("pre", "H4", "db_users_columns_snapshot", Map.of(
                        "columns", cols.toString()
                ));
            } catch (Exception metaEx) {
                log("pre", "H4", "db_users_columns_snapshot_failed", Map.of(
                        "exceptionClass", metaEx.getClass().getName(),
                        "exceptionMessage", String.valueOf(metaEx.getMessage())
                ));
            }
            // #region agent log
            log("pre", "H4", "db_userdetails_load_exception", Map.of(
                    "username", username,
                    "exceptionClass", ex.getClass().getName(),
                    "exceptionMessage", String.valueOf(ex.getMessage())
            ));
            // #endregion
            throw ex;
        }
        // #region agent log
        log("pre", "H4", "db_userdetails_load_result", Map.of(
                "username", username,
                "foundCount", users.size()
        ));
        // #endregion
        if (users.isEmpty()) {
            throw new UsernameNotFoundException("User not found");
        }
        User u = users.getFirst();
        return org.springframework.security.core.userdetails.User.builder()
                .username(u.getUsername())
                .password(u.getPasswordHash())
                .authorities(new SimpleGrantedAuthority("ROLE_" + u.getRole().name()))
                .build();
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
            payload.put("location", "DbUserDetailsService");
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

