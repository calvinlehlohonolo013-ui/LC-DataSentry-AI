package com.lcdigital.datasentry.ml;

import java.util.List;

public class CustomerSegmentationResult {

    private final int validCustomers;
    private final int invalidRecords;
    private final int duplicateRecordsSkipped;
    private final int numberOfClusters;
    private final int trainingIterations;
    private final double silhouetteScore;
    private final List<CustomerSegment> customers;
    private final int[] clusterCounts;
    private final boolean trainingSuccessful;

    public CustomerSegmentationResult(
            int validCustomers,
            int invalidRecords,
            int duplicateRecordsSkipped,
            int numberOfClusters,
            int trainingIterations,
            List<CustomerSegment> customers,
            int[] clusterCounts,
            boolean trainingSuccessful) {

        this(
                validCustomers,
                invalidRecords,
                duplicateRecordsSkipped,
                numberOfClusters,
                trainingIterations,
                0.0,
                customers,
                clusterCounts,
                trainingSuccessful
        );
    }

    public CustomerSegmentationResult(
            int validCustomers,
            int invalidRecords,
            int duplicateRecordsSkipped,
            int numberOfClusters,
            int trainingIterations,
            double silhouetteScore,
            List<CustomerSegment> customers,
            int[] clusterCounts,
            boolean trainingSuccessful) {

        this.validCustomers = validCustomers;
        this.invalidRecords = invalidRecords;
        this.duplicateRecordsSkipped = duplicateRecordsSkipped;
        this.numberOfClusters = numberOfClusters;
        this.trainingIterations = trainingIterations;
        this.silhouetteScore = silhouetteScore;
        this.customers = customers;
        this.clusterCounts = clusterCounts.clone();
        this.trainingSuccessful = trainingSuccessful;
    }

    public int getValidCustomers() {
        return validCustomers;
    }

    public int getInvalidRecords() {
        return invalidRecords;
    }

    public int getDuplicateRecordsSkipped() {
        return duplicateRecordsSkipped;
    }

    public int getNumberOfClusters() {
        return numberOfClusters;
    }

    public int getTrainingIterations() {
        return trainingIterations;
    }

    public double getSilhouetteScore() {
        return silhouetteScore;
    }

    public List<CustomerSegment> getCustomers() {
        return customers;
    }

    public int[] getClusterCounts() {
        return clusterCounts.clone();
    }

    public boolean isTrainingSuccessful() {
        return trainingSuccessful;
    }

    public static class CustomerSegment {

        private final String name;
        private final double age;
        private final double salary;
        private final int segment;

        public CustomerSegment(
                String name,
                double age,
                double salary,
                int segment) {

            this.name = name;
            this.age = age;
            this.salary = salary;
            this.segment = segment;
        }

        public String getName() {
            return name;
        }

        public double getAge() {
            return age;
        }

        public double getSalary() {
            return salary;
        }

        public int getSegment() {
            return segment;
        }
    }
}