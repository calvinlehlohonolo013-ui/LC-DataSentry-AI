package com.lcdigital.datasentry;

import com.lcdigital.datasentry.data.CSVDataImporter;
import com.lcdigital.datasentry.engine.cleaning.DataQualityAnalyzer;
import com.lcdigital.datasentry.engine.duplicate.DuplicateDetector;
import com.lcdigital.datasentry.engine.duplicate.DuplicateDetectionResult;
import com.lcdigital.datasentry.engine.anomaly.AnomalyDetector;
import com.lcdigital.datasentry.engine.anomaly.AnomalyDetectionResult;
import com.lcdigital.datasentry.engine.report.DataIntelligenceRecommender;
import com.lcdigital.datasentry.engine.report.HTMLReportGenerator;
import com.lcdigital.datasentry.ml.KMeansCustomerSegmenter;
import com.lcdigital.datasentry.ml.CustomerSegmentationResult;

import java.io.IOException;
import java.util.List;

public class DataSentryApplication {

    public static void main(String[] args) {

        System.out.println("======================================");
        System.out.println("          LC DATA SENTRY AI");
        System.out.println("======================================");
        System.out.println("Developed by: LC DIGITAL");
        System.out.println("Platform: AI Data Intelligence");
        System.out.println("Version: 1.0.0");
        System.out.println();

        try {
            CSVDataImporter importer = new CSVDataImporter();

            List<String[]> records =
                    importer.importCSV("datasets/customers.csv");

            System.out.println("CSV Import Engine: READY");

            importer.displayDatasetInformation(records);

            new DataQualityAnalyzer().analyze(records);

            DuplicateDetectionResult duplicateResult =
                    new DuplicateDetector().detectDuplicates(records);

            AnomalyDetectionResult anomalyResult =
                    new AnomalyDetector().detectSalaryAnomalies(records);

            CustomerSegmentationResult segmentationResult =
                    new KMeansCustomerSegmenter().trainAndSegment(records);

            new DataIntelligenceRecommender().generateRecommendations(records);

            new HTMLReportGenerator().generateReport(
                    records,
                    duplicateResult,
                    anomalyResult,
                    segmentationResult
            );

            System.out.println();
            System.out.println("Dataset analysis completed successfully!");

        } catch (IOException e) {
            System.out.println("Dataset processing failed: " + e.getMessage());
        }

        System.out.println();
        System.out.println("LC DATA SENTRY AI IS RUNNING!");
        System.out.println("======================================");
    }
}