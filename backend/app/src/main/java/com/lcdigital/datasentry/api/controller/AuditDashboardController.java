package com.lcdigital.datasentry.api.controller;

import com.lcdigital.datasentry.api.service.AuditDashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST API controller for the LC DataSentry AI audit dashboard.
 *
 * Access is restricted to administrators and analysts.
 */
@RestController
@RequestMapping("/api/audit")
public class AuditDashboardController {

    private final AuditDashboardService service;

    /**
     * Injects the audit dashboard service.
     */
    public AuditDashboardController(AuditDashboardService service) {
        this.service = service;
    }

    /**
     * Checks whether the authenticated user has the ADMIN role.
     */
    private boolean isAdministrator(Authentication authentication) {

        if (authentication == null) {
            return false;
        }

        return authentication.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
    }

    /**
     * Reads the authenticated user's database ID.
     */
    private long getUserId(Principal principal) {

        if (principal == null) {
            throw new SecurityException(
                    "Authentication is required.");
        }

        return Long.parseLong(principal.getName());
    }

    /**
     * GET /api/audit/dashboard
     *
     * Returns statistics, action summaries and recent audit events.
     */
    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboard(
            Principal principal,
            Authentication authentication) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("status", "SUCCESS");

        response.put(
                "dashboard",
                service.getDashboard(
                        getUserId(principal),
                        isAdministrator(authentication)));

        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/audit/logs?limit=20
     *
     * Returns recent audit records.
     */
    @GetMapping("/logs")
    public ResponseEntity<Map<String, Object>> getLogs(
            Principal principal,
            Authentication authentication,
            @RequestParam(defaultValue = "20") int limit) {

        List<Map<String, Object>> events =
                service.getRecentEvents(
                        getUserId(principal),
                        isAdministrator(authentication),
                        limit);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("status", "SUCCESS");
        response.put("totalEvents", events.size());
        response.put("events", events);

        return ResponseEntity.ok(response);
    }
}