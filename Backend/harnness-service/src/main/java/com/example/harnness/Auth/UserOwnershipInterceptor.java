package com.example.harnness.Auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

public class UserOwnershipInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (request.getRequestURI().startsWith("/auth/")) return true;
        Object variables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN, "User resource does not belong to the authenticated user");
            return false;
        }

        Object pathValue = variables instanceof Map<?, ?> pathVariables
                ? pathVariables.containsKey("userId")
                        ? pathVariables.get("userId")
                        : pathVariables.containsKey("user")
                                ? pathVariables.get("user")
                                : request.getRequestURI().contains("/notifications/") ? pathVariables.get("id") : null
                : null;
        String requestedUser = pathValue == null ? request.getParameter("user") : String.valueOf(pathValue);
        if (requestedUser == null) return true;

        String authenticatedUserId = authentication.getName();
        String authenticatedEmail =
                authentication.getPrincipal() instanceof Jwt jwt ? jwt.getClaimAsString("email") : null;
        if (!requestedUser.equals(authenticatedUserId) && !requestedUser.equalsIgnoreCase(authenticatedEmail)) {
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN, "User resource does not belong to the authenticated user");
            return false;
        }
        return true;
    }
}
