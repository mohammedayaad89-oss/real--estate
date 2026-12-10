package com.realestate.config;

import com.realestate.util.AppException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Enforces session-based authentication on all /api/** endpoints except /api/auth/login.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String SESSION_ADMIN_ID = "ADMIN_ID";
    public static final String SESSION_ADMIN_USERNAME = "ADMIN_USERNAME";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String uri = request.getRequestURI();
        if ("/api/auth/login".equals(uri)) {
            return true;
        }
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(SESSION_ADMIN_ID) == null) {
            throw AppException.unauthorized("Authentication required. Please log in.");
        }
        return true;
    }
}
