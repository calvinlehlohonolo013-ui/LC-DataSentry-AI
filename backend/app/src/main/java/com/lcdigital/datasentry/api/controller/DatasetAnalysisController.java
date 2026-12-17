package com.lcdigital.datasentry.api.controller;

import com.lcdigital.datasentry.api.service.DatasetAnalysisService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/datasets")
public class DatasetAnalysisController {

    private final DatasetAnalysisService analysisService;

    public DatasetAnalysisController(
            DatasetAnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @PostMapping("/{filename}/analyze")
    public ResponseEntity<Map<String, Object>> analyzeDataset(
            @PathVariable String filename,
            Authentication authentication) {

        try {
            long userId = Long.parseLong(
                    authentication.getName()
            );

            Map<String, Object> result =
                    analysisService.analyzeDataset(filename, userId);

            return ResponseEntity.ok(result);

        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    Map.of("error", e.getMessage())
            );

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", e.getMessage())
            );

        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("error", e.getMessage())
            );
        }
    }
}