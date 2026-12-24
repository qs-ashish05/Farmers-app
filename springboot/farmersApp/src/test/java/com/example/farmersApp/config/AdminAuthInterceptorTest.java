package com.example.farmersApp.config;

import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.services.AdminSessionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AdminAuthInterceptorTest {

    @Mock
    private AdminSessionService adminSessionService;

    @InjectMocks
    private AdminAuthInterceptor interceptor;

    @Test
    void allowsFarmerToAccessProductCollectionRoute() throws Exception {
        MockHttpServletRequest request = authorizedRequest("/api/v1/products");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(adminSessionService.isValid("valid-token")).thenReturn(true);
        when(adminSessionService.getRole("valid-token")).thenReturn(Roles.FARMER);
        when(adminSessionService.getUserId("valid-token")).thenReturn("123456");

        assertTrue(interceptor.preHandle(request, response, new Object()));
        assertEquals("123456", request.getAttribute("authenticatedUserId"));
        assertEquals(Roles.FARMER, request.getAttribute("authenticatedUserRole"));
    }

    @Test
    void allowsAuthenticatedUserToAccessPasswordChangeRoute() throws Exception {
        MockHttpServletRequest request = authorizedRequest("/api/v1/auth/password");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(adminSessionService.isValid("valid-token")).thenReturn(true);
        when(adminSessionService.getRole("valid-token")).thenReturn(Roles.FARMER);
        when(adminSessionService.getUserId("valid-token")).thenReturn("123456");

        assertTrue(interceptor.preHandle(request, response, new Object()));
        assertEquals("123456", request.getAttribute("authenticatedUserId"));
    }

    @Test
    void deniesPasswordChangeWithoutAnAuthenticatedSession() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/auth/password");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, new Object()));
        assertEquals(401, response.getStatus());
    }

    @Test
    void deniesFarmerAccessToAdminRoutes() throws Exception {
        MockHttpServletRequest request = authorizedRequest("/api/v1/admin/requests/pending");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(adminSessionService.isValid("valid-token")).thenReturn(true);
        when(adminSessionService.getRole("valid-token")).thenReturn(Roles.FARMER);

        assertFalse(interceptor.preHandle(request, response, new Object()));
        assertEquals(403, response.getStatus());
    }

    @Test
    void allowsCorsPreflightToProtectedRouteWithoutAuthentication() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/v1/products");
        request.addHeader("Origin", "https://frontend.example");
        request.addHeader("Access-Control-Request-Method", "GET");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, new Object()));
        verifyNoInteractions(adminSessionService);
    }

    private MockHttpServletRequest authorizedRequest(String requestUri) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI(requestUri);
        request.addHeader("Authorization", "Bearer valid-token");
        return request;
    }
}