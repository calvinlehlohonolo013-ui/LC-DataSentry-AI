package com.lcdigital.datasentry.api.service;

import com.lcdigital.datasentry.api.repository.DatasetManagementRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Provides the business logic for dataset management.
 *
 * The service connects the REST controller to the repository.
 */
@Service
public class DatasetManagementService {

    private final DatasetManagementRepository repository;

    /**
     * Injects the dataset management repository.
     */
    public DatasetManagementService(
            DatasetManagementRepository repository) {

        this.repository = repository;
    }

    /**
     * Returns datasets belonging to a user.
     */
    public List<Map<String, Object>> getDatasets(long userId) {
        return repository.findAllByUser(userId);
    }

    /**
     * Returns a single dataset belonging to a user.
     *
     * @return dataset details, or null when not found
     */
    public Map<String, Object> getDataset(
            long datasetId, long userId) {

        return repository.findById(datasetId, userId);
    }

    /**
     * Retrieves the analysis history of a user's dataset.
     *
     * First verifies that the user owns the dataset.
     */
    public List<Map<String, Object>> getAnalysisHistory(
            long datasetId, long userId) {

        if (repository.findById(datasetId, userId) == null) {
            throw new IllegalArgumentException(
                    "Dataset was not found or you do not have access to it.");
        }

        return repository.findAnalysisHistory(datasetId, userId);
    }
}