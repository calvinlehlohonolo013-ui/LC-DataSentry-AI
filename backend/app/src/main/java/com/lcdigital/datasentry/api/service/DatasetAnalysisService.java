package com.lcdigital.datasentry.api.service;

import com.lcdigital.datasentry.api.repository.AnalysisRepository;
import com.lcdigital.datasentry.api.repository.AnalysisDetailRepository;
import com.lcdigital.datasentry.api.repository.AuditRepository;
import com.lcdigital.datasentry.api.repository.DatasetAccessRepository;
import com.lcdigital.datasentry.data.CSVDataImporter;
import com.lcdigital.datasentry.engine.cleaning.DataQualityAnalyzer;
import com.lcdigital.datasentry.engine.cleaning.DataQualityResult;
import com.lcdigital.datasentry.engine.duplicate.DuplicateDetector;
import com.lcdigital.datasentry.engine.duplicate.DuplicateDetectionResult;
import com.lcdigital.datasentry.engine.anomaly.AnomalyDetector;
import com.lcdigital.datasentry.engine.anomaly.AnomalyDetectionResult;
import com.lcdigital.datasentry.engine.report.DataIntelligenceRecommender;
import com.lcdigital.datasentry.engine.report.HTMLReportGenerator;
import com.lcdigital.datasentry.ml.CustomerSegmentationResult;
import com.lcdigital.datasentry.ml.KMeansCustomerSegmenter;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DatasetAnalysisService {

    private final Path uploadDirectory =
            Path.of("datasets", "uploads").toAbsolutePath().normalize();

    private final DatasetAccessRepository datasetAccessRepository;
    private final AnalysisRepository analysisRepository;
    private final AnalysisDetailRepository analysisDetailRepository;
    private final AuditRepository auditRepository;

    public DatasetAnalysisService(
            DatasetAccessRepository datasetAccessRepository,
            AnalysisRepository analysisRepository,
            AnalysisDetailRepository analysisDetailRepository,
            AuditRepository auditRepository) {

        this.datasetAccessRepository = datasetAccessRepository;
        this.analysisRepository = analysisRepository;
        this.analysisDetailRepository = analysisDetailRepository;
        this.auditRepository = auditRepository;
    }

    public Map<String, Object> analyzeDataset(
            String storedFilename,
            long userId) throws IOException {

        if (storedFilename == null
                || !storedFilename.toLowerCase().endsWith(".csv")
                || storedFilename.contains("/")
                || storedFilename.contains("\\")) {

            throw new IllegalArgumentException(
                    "Invalid dataset filename."
            );
        }

        if (!datasetAccessRepository.belongsToUser(
                storedFilename, userId)) {

            throw new SecurityException(
                    "You do not have permission to analyse this dataset."
            );
        }

        long datasetId = datasetAccessRepository.findDatasetId(
                storedFilename, userId
        );

        Path datasetPath =
                uploadDirectory.resolve(storedFilename).normalize();

        if (!datasetPath.startsWith(uploadDirectory)
                || !Files.isRegularFile(datasetPath)) {

            throw new IOException("Uploaded dataset was not found.");
        }

        CSVDataImporter importer = new CSVDataImporter();

        List<String[]> records =
                importer.importCSV(datasetPath.toString());

        if (records.size() < 2) {
            throw new IllegalArgumentException(
                    "The dataset must contain a header and at least one data row."
            );
        }

        System.out.println("\n======================================");
        System.out.println("LC DATA SENTRY AI - DATASET ANALYSIS");
        System.out.println("======================================");

        DataQualityResult qualityResult =
                new DataQualityAnalyzer().analyze(records);

        DuplicateDetectionResult duplicateResult =
                new DuplicateDetector().detectDuplicates(records);

        AnomalyDetectionResult anomalyResult =
                new AnomalyDetector().detectSalaryAnomalies(records);

        CustomerSegmentationResult segmentationResult =
                new KMeansCustomerSegmenter().trainAndSegment(records);

        new DataIntelligenceRecommender()
                .generateRecommendations(records);

        new HTMLReportGenerator().generateReport(
                records,
                duplicateResult,
                anomalyResult,
                segmentationResult
        );

        int invalidValues =
                qualityResult.getInvalidAges()
                + qualityResult.getInvalidSalaries();

        int clusterCount = segmentationResult.isTrainingSuccessful()
                ? segmentationResult.getNumberOfClusters()
                : -1;

        double silhouetteScore =
                segmentationResult.getSilhouetteScore();

        long analysisId = analysisRepository.saveAnalysis(
                datasetId,
                userId,
                qualityResult.getQualityScore(),
                qualityResult.getMissingValues(),
                invalidValues,
                duplicateResult.getDuplicateRecords(),
                duplicateResult.getDuplicateCustomerIds(),
                anomalyResult.getStatisticalAnomalies(),
                clusterCount,
                silhouetteScore
        );

        saveSummaryFindings(
                analysisId,
                qualityResult,
                duplicateResult,
                anomalyResult
        );

        saveSummaryRecommendations(
                analysisId,
                qualityResult,
                duplicateResult,
                anomalyResult
        );

        try {
            auditRepository.logAction(
                    userId,
                    "DATASET_ANALYSIS_COMPLETED",
                    "ANALYSIS",
                    String.valueOf(analysisId),
                    "Dataset analysis completed"
            );
        } catch (RuntimeException auditError) {
            System.err.println(
                    "Audit logging failed: " + auditError.getMessage()
            );
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("status", "COMPLETED");
        result.put("analysisId", analysisId);
        result.put("datasetId", datasetId);
        result.put("filename", storedFilename);
        result.put("totalRows", records.size() - 1);
        result.put("totalColumns", records.get(0).length);
        result.put("qualityScore", qualityResult.getQualityScore());
        result.put("missingValues", qualityResult.getMissingValues());
        result.put("invalidValues", invalidValues);
        result.put("duplicateRecords",
                duplicateResult.getDuplicateRecords());
        result.put("duplicateCustomerIds",
                duplicateResult.getDuplicateCustomerIds());
        result.put("statisticalAnomalies",
                anomalyResult.getStatisticalAnomalies());
        result.put("numberOfClusters",
                segmentationResult.getNumberOfClusters());
        result.put("silhouetteScore", silhouetteScore);
        result.put("segmentationSuccessful",
                segmentationResult.isTrainingSuccessful());
        result.put("reportPath",
                "reports/LC_DataSentry_AI_Report.html");

        return result;
    }

    private void saveSummaryFindings(
            long analysisId,
            DataQualityResult quality,
            DuplicateDetectionResult duplicates,
            AnomalyDetectionResult anomalies) {

        if (quality.getMissingValues() > 0) {
            analysisDetailRepository.saveAnomaly(
                    analysisId,
                    null,
                    "MULTIPLE_COLUMNS",
                    String.valueOf(quality.getMissingValues()),
                    "MISSING_VALUES",
                    "MEDIUM",
                    "Missing values were detected in the dataset."
            );
        }

        int invalidValues =
                quality.getInvalidAges() + quality.getInvalidSalaries();

        if (invalidValues > 0) {
            analysisDetailRepository.saveAnomaly(
                    analysisId,
                    null,
                    "MULTIPLE_COLUMNS",
                    String.valueOf(invalidValues),
                    "INVALID_VALUES",
                    "HIGH",
                    "Invalid age or salary values were detected."
            );
        }

        if (duplicates.getDuplicateRecords() > 0) {
            analysisDetailRepository.saveAnomaly(
                    analysisId,
                    null,
                    "MULTIPLE_COLUMNS",
                    String.valueOf(duplicates.getDuplicateRecords()),
                    "DUPLICATE_RECORDS",
                    "MEDIUM",
                    "Duplicate records were detected."
            );
        }

        if (duplicates.getDuplicateCustomerIds() > 0) {
            analysisDetailRepository.saveAnomaly(
                    analysisId,
                    null,
                    "CustomerID",
                    String.valueOf(duplicates.getDuplicateCustomerIds()),
                    "DUPLICATE_CUSTOMER_IDS",
                    "HIGH",
                    "Repeated customer IDs were detected."
            );
        }

        if (anomalies.getStatisticalAnomalies() > 0) {
            analysisDetailRepository.saveAnomaly(
                    analysisId,
                    null,
                    "Salary",
                    String.valueOf(anomalies.getStatisticalAnomalies()),
                    "STATISTICAL_ANOMALIES",
                    "HIGH",
                    "Statistical salary outliers were detected."
            );
        }
    }

    private void saveSummaryRecommendations(
            long analysisId,
            DataQualityResult quality,
            DuplicateDetectionResult duplicates,
            AnomalyDetectionResult anomalies) {

        if (quality.getMissingValues() > 0) {
            analysisDetailRepository.saveRecommendation(
                    analysisId,
                    "Resolve missing values",
                    "Review records containing missing values and complete or correct the affected fields.",
                    quality.getMissingValues(),
                    "MEDIUM"
            );
        }

        int invalidValues =
                quality.getInvalidAges() + quality.getInvalidSalaries();

        if (invalidValues > 0) {
            analysisDetailRepository.saveRecommendation(
                    analysisId,
                    "Correct invalid data",
                    "Check invalid age and salary values against the original records.",
                    invalidValues,
                    "HIGH"
            );
        }

        if (duplicates.getDuplicateRecords() > 0) {
            analysisDetailRepository.saveRecommendation(
                    analysisId,
                    "Review duplicate records",
                    "Investigate duplicate rows before removing or merging records.",
                    duplicates.getDuplicateRecords(),
                    "MEDIUM"
            );
        }

        if (duplicates.getDuplicateCustomerIds() > 0) {
            analysisDetailRepository.saveRecommendation(
                    analysisId,
                    "Investigate repeated customer IDs",
                    "Check repeated customer identifiers to prevent incorrect customer records.",
                    duplicates.getDuplicateCustomerIds(),
                    "HIGH"
            );
        }

        if (anomalies.getStatisticalAnomalies() > 0) {
            analysisDetailRepository.saveRecommendation(
                    analysisId,
                    "Review statistical outliers",
                    "Investigate salary values outside the detected statistical limits.",
                    anomalies.getStatisticalAnomalies(),
                    "HIGH"
            );
        }
    }
}