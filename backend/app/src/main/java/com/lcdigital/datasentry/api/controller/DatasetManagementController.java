package com.lcdigital.datasentry.api.controller;

import com.lcdigital.datasentry.api.service.DatasetManagementService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST API endpoints for managing uploaded datasets.
 *
 * Authentication is required. The authenticated user's ID
 * is obtained from the Spring Security principal.
 */
@RestController
@RequestMapping("/api/management/datasets")
public class DatasetManagementController {

    private final DatasetManagementService service;

    /**
     * Injects the dataset management service.
     */
    public DatasetManagementController(
            DatasetManagementService service) {

        this.service = service;
    }

    /**
     * Reads the authenticated user's ID.
     *
     * The JWT authentication filter sets the principal name
     * to the user's database ID.
     */
    private long getUserId(Principal principal) {

        if (principal == null) {
            throw new SecurityException(
                    "Authentication is required.");
        }

        return Long.parseLong(principal.getName());
    }

    /**
     * GET /api/management/datasets
     *
     * Lists all datasets belonging to the logged-in user.
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> getDatasets(
            Principal principal) {

        List<Map<String, Object>> datasets =
                service.getDatasets(getUserId(principal));

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("status", "SUCCESS");
        response.put("totalDatasets", datasets.size());
        response.put("datasets", datasets);

        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/management/datasets/{datasetId}
     *
     * Displays details of one dataset.
     */
    @GetMapping("/{datasetId}")
    public ResponseEntity<Map<String, Object>> getDataset(
            @PathVariable long datasetId,
            Principal principal) {

        Map<String, Object> dataset =
                service.getDataset(datasetId, getUserId(principal));

        // Return HTTP 404 when the dataset does not exist
        // or does not belong to the authenticated user.
        if (dataset == null) {
            return ResponseEntity.notFound().build();
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("status", "SUCCESS");
        response.put("dataset", dataset);

        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/management/datasets/{datasetId}/history
     *
     * Displays all saved analysis results for a dataset.
     */
    @GetMapping("/{datasetId}/history")
    public ResponseEntity<Map<String, Object>> getAnalysisHistory(
            @PathVariable long datasetId,
            Principal principal) {

        List<Map<String, Object>> history =
                service.getAnalysisHistory(
                        datasetId, getUserId(principal));

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("status", "SUCCESS");
        response.put("datasetId", datasetId);
        response.put("totalAnalyses", history.size());
        response.put("history", history);

        return ResponseEntity.ok(response);
    }
}