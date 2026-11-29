package com.example.farmersApp.services;

import com.example.farmersApp.enums.Roles;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AdminSessionService {

    private static final int SESSION_HOURS = 8;

    private final Map<String, SessionInfo> sessions = new ConcurrentHashMap<>();

    public String createSession(String userId, Roles role) {
        String token = UUID.randomUUID().toString();
        sessions.put(token, new SessionInfo(userId, role, LocalDateTime.now().plusHours(SESSION_HOURS)));
        return token;
    }

    public boolean isValid(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        SessionInfo info = sessions.get(token);
        if (info == null) {
            return false;
        }
        if (LocalDateTime.now().isAfter(info.expiresAt())) {
            sessions.remove(token);
            return false;
        }
        return true;
    }

    public String getUserId(String token) {
        SessionInfo info = sessions.get(token);
        return info == null ? null : info.userId();
    }

    public Roles getRole(String token) {
        SessionInfo info = sessions.get(token);
        return info == null ? null : info.role();
    }

    public void invalidate(String token) {
        sessions.remove(token);
    }

    private record SessionInfo(String userId, Roles role, LocalDateTime expiresAt) {
    }
}
