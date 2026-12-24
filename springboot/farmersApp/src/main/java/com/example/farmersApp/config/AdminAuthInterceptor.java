package com.example.farmersApp.config;

import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.services.AdminSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AdminAuthInterceptor implements HandlerInterceptor {

    @Autowired
    private AdminSessionService adminSessionService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (CorsUtils.isPreFlightRequest(request)) {
            return true;
        }

        String authHeader = request.getHeader("Authorization");
        String token = null;

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7).trim();
        }

        if (!adminSessionService.isValid(token)) {
            return reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Login required. Please authenticate and pass Authorization: Bearer <token>.");
        }

        Roles role = adminSessionService.getRole(token);
        if (request.getRequestURI().startsWith("/api/v1/admin/") && role != Roles.ADMIN) {
            return reject(response, HttpServletResponse.SC_FORBIDDEN, "Administrator access required.");
        }
        if (request.getRequestURI().startsWith("/api/v1/products")
                && role != Roles.FARMER && role != Roles.USER) {
            return reject(response, HttpServletResponse.SC_FORBIDDEN, "Farmer or user account required to manage products.");
        }

        request.setAttribute("adminUserId", adminSessionService.getUserId(token));
        request.setAttribute("authenticatedUserId", adminSessionService.getUserId(token));
        request.setAttribute("authenticatedUserRole", role);
        return true;
    }

    private boolean reject(HttpServletResponse response, int status, String message) throws Exception {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"success\":false,\"message\":\"" + message + "\"}");
        return false;
    }
}
