package com.lcdigital.datasentry.api.service;

import com.lcdigital.datasentry.api.repository.AuditDashboardRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Business logic for the LC DataSentry AI audit dashboard.
 *
 * Administrators can view platform-wide audit information.
 * Other permitted users can only view their own audit records.
 */
@Service
public class AuditDashboardService {

    private final AuditDashboardRepository repository;

    /**
     * Injects the audit dashboard repository.
     */
    public AuditDashboardService(
            AuditDashboardRepository repository) {

        this.repository = repository;
    }

    /**
     * Builds the complete audit dashboard response.
     */
    public Map<String, Object> getDashboard(
            long userId, boolean admin) {

        Map<String, Object> dashboard = new LinkedHashMap<>();

        dashboard.put(
                "statistics",
                repository.getStatistics(userId, admin));

        dashboard.put(
                "actionSummary",
                repository.getActionSummary(userId, admin));

        dashboard.put(
                "recentEvents",
                repository.getRecentEvents(userId, admin, 20));

        dashboard.put("accessLevel", admin ? "PLATFORM" : "PERSONAL");

        return dashboard;
    }

    /**
     * Returns recent audit events with a caller-selected limit.
     */
    public List<Map<String, Object>> getRecentEvents(
            long userId, boolean admin, int limit) {

        return repository.getRecentEvents(userId, admin, limit);
    }
}