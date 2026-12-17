package com.lcdigital.datasentry.api.controller;

import com.lcdigital.datasentry.api.service.DatasetUploadService;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/datasets")
public class DatasetController {

    private final DatasetUploadService uploadService;

    public DatasetController(
            DatasetUploadService uploadService) {
        this.uploadService = uploadService;
    }

    @PostMapping(
            value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<Map<String, Object>> uploadDataset(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {

        try {
            long userId = Long.parseLong(
                    authentication.getName()
            );

            Map<String, Object> result =
                    uploadService.uploadCSV(userId, file);

            result.put(
                    "message",
                    "Dataset uploaded and registered successfully."
            );

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(result);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", e.getMessage())
            );

        } catch (IOException e) {
            return ResponseEntity.status(
                    HttpStatus.INTERNAL_SERVER_ERROR
            ).body(
                    Map.of("error", "The dataset could not be saved.")
            );

        } catch (RuntimeException e) {
            return ResponseEntity.status(
                    HttpStatus.INTERNAL_SERVER_ERROR
            ).body(
                    Map.of("error", "Dataset registration failed.")
            );
        }
    }
}