package com.lcdigital.datasentry.api.service;

import com.lcdigital.datasentry.api.repository.DatasetRepository;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class DatasetUploadService {

    private static final long MAX_FILE_SIZE =
            20L * 1024 * 1024;

    private final Path uploadDirectory =
            Path.of("datasets", "uploads")
                    .toAbsolutePath()
                    .normalize();

    private final DatasetRepository datasetRepository;

    public DatasetUploadService(
            DatasetRepository datasetRepository) {
        this.datasetRepository = datasetRepository;
    }

    public Map<String, Object> uploadCSV(
            long userId,
            MultipartFile file) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please select a CSV file."
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "File size exceeds the 20 MB limit."
            );
        }

        String originalFilename =
                file.getOriginalFilename();

        if (originalFilename == null
                || !originalFilename.toLowerCase().endsWith(".csv")) {
            throw new IllegalArgumentException(
                    "Only CSV files are accepted."
            );
        }

        Files.createDirectories(uploadDirectory);

        String storedFilename =
                UUID.randomUUID() + ".csv";

        Path destination =
                uploadDirectory.resolve(storedFilename).normalize();

        if (!destination.startsWith(uploadDirectory)) {
            throw new SecurityException(
                    "Invalid upload destination."
            );
        }

        file.transferTo(destination);

        try {
            long datasetId = datasetRepository.saveDataset(
                    userId,
                    originalFilename,
                    storedFilename,
                    destination.toString(),
                    file.getSize()
            );

            Map<String, Object> result =
                    new LinkedHashMap<>();

            result.put("datasetId", datasetId);
            result.put("storedFilename", storedFilename);
            result.put("originalFilename", originalFilename);
            result.put("status", "UPLOADED");

            return result;

        } catch (RuntimeException e) {
            Files.deleteIfExists(destination);
            throw e;
        }
    }
}