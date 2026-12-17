package com.lcdigital.datasentry.ml;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class KMeansCustomerSegmenter {

    private static final int MIN_K = 2;
    private static final int MAX_K = 5;
    private static final int MAX_ITERATIONS = 100;

    public CustomerSegmentationResult trainAndSegment(List<String[]> records) {

        System.out.println();
        System.out.println("========== ADVANCED K-MEANS MACHINE LEARNING ==========");

        if (records == null || records.size() < 2) {
            System.out.println("Training failed: No customer records available.");
            return failedResult(0, 0, 0);
        }

        int ageIndex = -1;
        int salaryIndex = -1;
        int customerIdIndex = -1;
        int nameIndex = -1;

        String[] headings = records.get(0);

        for (int i = 0; i < headings.length; i++) {
            String heading = headings[i].trim();

            if (heading.equalsIgnoreCase("Age")) {
                ageIndex = i;
            } else if (heading.equalsIgnoreCase("Salary")) {
                salaryIndex = i;
            } else if (heading.equalsIgnoreCase("CustomerID")) {
                customerIdIndex = i;
            } else if (heading.equalsIgnoreCase("Name")) {
                nameIndex = i;
            }
        }

        if (ageIndex == -1 || salaryIndex == -1
                || customerIdIndex == -1) {
            System.out.println("Training failed: Required columns missing.");
            return failedResult(0, 0, 0);
        }

        Map<String, Integer> idCounts = new HashMap<>();

        for (int i = 1; i < records.size(); i++) {
            String[] row = records.get(i);

            if (row == null || row.length <= customerIdIndex) {
                continue;
            }

            String id = row[customerIdIndex].trim().toLowerCase();

            if (!id.isEmpty()) {
                idCounts.put(id, idCounts.getOrDefault(id, 0) + 1);
            }
        }

        List<double[]> customers = new ArrayList<>();
        List<String> names = new ArrayList<>();

        int invalidRecords = 0;
        int duplicateRecordsSkipped = 0;

        double minAge = Double.MAX_VALUE;
        double maxAge = -Double.MAX_VALUE;
        double minSalary = Double.MAX_VALUE;
        double maxSalary = -Double.MAX_VALUE;

        for (int i = 1; i < records.size(); i++) {

            String[] row = records.get(i);

            try {
                if (row == null || row.length <= Math.max(
                        customerIdIndex, Math.max(ageIndex, salaryIndex))) {
                    invalidRecords++;
                    continue;
                }

                String customerId = row[customerIdIndex]
                        .trim().toLowerCase();

                if (customerId.isEmpty()) {
                    invalidRecords++;
                    continue;
                }

                if (idCounts.getOrDefault(customerId, 0) > 1) {
                    duplicateRecordsSkipped++;
                    continue;
                }

                double age = Double.parseDouble(row[ageIndex].trim());
                double salary = Double.parseDouble(row[salaryIndex].trim());

                if (!Double.isFinite(age) || !Double.isFinite(salary)
                        || age < 0 || age > 120 || salary < 0) {
                    invalidRecords++;
                    continue;
                }

                customers.add(new double[]{age, salary});

                String name = nameIndex >= 0 && row.length > nameIndex
                        ? row[nameIndex].trim() : "Unknown";

                names.add(name.isEmpty() ? "Unknown" : name);

                minAge = Math.min(minAge, age);
                maxAge = Math.max(maxAge, age);
                minSalary = Math.min(minSalary, salary);
                maxSalary = Math.max(maxSalary, salary);

            } catch (NumberFormatException e) {
                invalidRecords++;
            }
        }

        System.out.println("Valid unique customers: " + customers.size());
        System.out.println("Invalid records skipped: " + invalidRecords);
        System.out.println("Records with duplicated IDs excluded: "
                + duplicateRecordsSkipped);

        if (customers.size() < MIN_K) {
            System.out.println("Not enough valid customers for clustering.");

            return failedResult(
                    customers.size(),
                    invalidRecords,
                    duplicateRecordsSkipped
            );
        }

        double[][] data = new double[customers.size()][2];

        for (int i = 0; i < customers.size(); i++) {
            double[] customer = customers.get(i);

            data[i][0] = normalize(customer[0], minAge, maxAge);
            data[i][1] = normalize(customer[1], minSalary, maxSalary);
        }

        int maximumK = Math.min(MAX_K, customers.size() - 1);

        System.out.println();
        System.out.println("========== AUTOMATIC CLUSTER EVALUATION ==========");
        System.out.println("Testing cluster counts from "
                + MIN_K + " to " + maximumK);

        ModelResult bestModel = null;

        for (int k = MIN_K; k <= maximumK; k++) {

            ModelResult model = trainModel(data, k);

            if (model == null) {
                System.out.println("K = " + k
                        + " | Could not produce valid clusters.");
                continue;
            }

            model.silhouetteScore = calculateSilhouette(
                    data, model.assignments, model.clusterCounts, k
            );

            System.out.printf(
                    "K = %d | Silhouette Score: %.4f | Iterations: %d%n",
                    k, model.silhouetteScore, model.iterations
            );

            if (bestModel == null
                    || model.silhouetteScore > bestModel.silhouetteScore) {
                bestModel = model;
            }
        }

        if (bestModel == null) {
            System.out.println("Training failed: No suitable model found.");

            return failedResult(
                    customers.size(),
                    invalidRecords,
                    duplicateRecordsSkipped
            );
        }

        int selectedK = bestModel.k;
        int[] finalClusterCounts = bestModel.clusterCounts;
        int[] assignments = bestModel.assignments;
        int iterations = bestModel.iterations;
        double silhouetteScore = bestModel.silhouetteScore;

        System.out.println();
        System.out.println("========== SELECTED MACHINE LEARNING MODEL ==========");
        System.out.println("Selected number of clusters: " + selectedK);
        System.out.printf("Best Silhouette Score: %.4f%n", silhouetteScore);
        System.out.println("Training completed successfully.");
        System.out.println("Training iterations: " + iterations);

        List<CustomerSegmentationResult.CustomerSegment> segmentResults =
                new ArrayList<>();

        System.out.println();
        System.out.println("CUSTOMER SEGMENT RESULTS:");

        for (int i = 0; i < customers.size(); i++) {

            int cluster = assignments[i];
            double[] customer = customers.get(i);

            segmentResults.add(
                    new CustomerSegmentationResult.CustomerSegment(
                            names.get(i),
                            customer[0],
                            customer[1],
                            cluster + 1
                    )
            );

            System.out.printf(
                    "%s | Age: %.0f | Salary: R%.2f | Segment: %d%n",
                    names.get(i),
                    customer[0],
                    customer[1],
                    cluster + 1
            );
        }

        System.out.println();
        System.out.println("CLUSTER SUMMARY:");

        for (int cluster = 0; cluster < selectedK; cluster++) {
            System.out.println("Segment " + (cluster + 1)
                    + ": " + finalClusterCounts[cluster] + " customers");
        }

        System.out.println("====================================================");

        return new CustomerSegmentationResult(
                customers.size(),
                invalidRecords,
                duplicateRecordsSkipped,
                selectedK,
                iterations,
                silhouetteScore,
                segmentResults,
                finalClusterCounts,
                true
        );
    }

    private ModelResult trainModel(double[][] data, int k) {

        double[][] centroids = initializeCentroids(data, k);

        int[] assignments = new int[data.length];
        int iterations = 0;

        for (int iteration = 0; iteration < MAX_ITERATIONS; iteration++) {

            boolean changed = false;

            for (int i = 0; i < data.length; i++) {

                int closestCluster = 0;
                double minimumDistance = distance(data[i], centroids[0]);

                for (int cluster = 1; cluster < k; cluster++) {

                    double currentDistance =
                            distance(data[i], centroids[cluster]);

                    if (currentDistance < minimumDistance) {
                        minimumDistance = currentDistance;
                        closestCluster = cluster;
                    }
                }

                if (iteration == 0 || assignments[i] != closestCluster) {
                    changed = true;
                }

                assignments[i] = closestCluster;
            }

            double[][] newCentroids = new double[k][2];
            int[] clusterCounts = new int[k];

            for (int i = 0; i < data.length; i++) {

                int cluster = assignments[i];

                newCentroids[cluster][0] += data[i][0];
                newCentroids[cluster][1] += data[i][1];

                clusterCounts[cluster]++;
            }

            for (int cluster = 0; cluster < k; cluster++) {

                if (clusterCounts[cluster] > 0) {
                    newCentroids[cluster][0] /= clusterCounts[cluster];
                    newCentroids[cluster][1] /= clusterCounts[cluster];

                    centroids[cluster] = newCentroids[cluster];
                }
            }

            iterations = iteration + 1;

            if (!changed) {
                break;
            }
        }

        int[] finalCounts = new int[k];

        for (int assignment : assignments) {
            finalCounts[assignment]++;
        }

        for (int count : finalCounts) {
            if (count == 0) {
                return null;
            }
        }

        return new ModelResult(
                k, assignments, finalCounts, iterations
        );
    }

    private double[][] initializeCentroids(double[][] data, int k) {

        Random random = new Random(42 + k);

        double[][] centroids = new double[k][2];

        boolean[] selected = new boolean[data.length];

        int firstIndex = random.nextInt(data.length);

        centroids[0] = data[firstIndex].clone();
        selected[firstIndex] = true;

        for (int c = 1; c < k; c++) {

            double[] distances = new double[data.length];
            double totalDistance = 0;

            for (int i = 0; i < data.length; i++) {

                if (selected[i]) {
                    continue;
                }

                double minimumDistance = Double.MAX_VALUE;

                for (int previous = 0; previous < c; previous++) {
                    double currentDistance =
                            distance(data[i], centroids[previous]);

                    minimumDistance = Math.min(
                            minimumDistance, currentDistance
                    );
                }

                distances[i] = minimumDistance * minimumDistance;
                totalDistance += distances[i];
            }

            int chosenIndex = -1;

            if (totalDistance > 0) {

                double target = random.nextDouble() * totalDistance;
                double cumulative = 0;

                for (int i = 0; i < data.length; i++) {

                    if (selected[i]) {
                        continue;
                    }

                    cumulative += distances[i];

                    if (cumulative >= target) {
                        chosenIndex = i;
                        break;
                    }
                }
            }

            if (chosenIndex == -1) {
                for (int i = 0; i < data.length; i++) {
                    if (!selected[i]) {
                        chosenIndex = i;
                        break;
                    }
                }
            }

            centroids[c] = data[chosenIndex].clone();
            selected[chosenIndex] = true;
        }

        return centroids;
    }

    private double calculateSilhouette(
            double[][] data,
            int[] assignments,
            int[] clusterCounts,
            int k) {

        double totalSilhouette = 0;

        for (int i = 0; i < data.length; i++) {

            int ownCluster = assignments[i];

            if (clusterCounts[ownCluster] == 1) {
                continue;
            }

            double ownDistance = 0;
            int ownCount = 0;

            for (int j = 0; j < data.length; j++) {

                if (i != j && assignments[j] == ownCluster) {
                    ownDistance += distance(data[i], data[j]);
                    ownCount++;
                }
            }

            double a = ownCount == 0 ? 0 : ownDistance / ownCount;

            double b = Double.MAX_VALUE;

            for (int otherCluster = 0; otherCluster < k; otherCluster++) {

                if (otherCluster == ownCluster
                        || clusterCounts[otherCluster] == 0) {
                    continue;
                }

                double otherDistance = 0;
                int otherCount = 0;

                for (int j = 0; j < data.length; j++) {

                    if (assignments[j] == otherCluster) {
                        otherDistance += distance(data[i], data[j]);
                        otherCount++;
                    }
                }

                if (otherCount > 0) {
                    double average = otherDistance / otherCount;
                    b = Math.min(b, average);
                }
            }

            if (b == Double.MAX_VALUE) {
                continue;
            }

            double denominator = Math.max(a, b);

            double silhouette = denominator == 0
                    ? 0 : (b - a) / denominator;

            totalSilhouette += silhouette;
        }

        return totalSilhouette / data.length;
    }

    private CustomerSegmentationResult failedResult(
            int validCustomers,
            int invalidRecords,
            int duplicateRecordsSkipped) {

        return new CustomerSegmentationResult(
                validCustomers,
                invalidRecords,
                duplicateRecordsSkipped,
                0,
                0,
                new ArrayList<>(),
                new int[0],
                false
        );
    }

    private double normalize(
            double value, double minimum, double maximum) {

        if (maximum == minimum) {
            return 0.0;
        }

        return (value - minimum) / (maximum - minimum);
    }

    private double distance(double[] first, double[] second) {

        double ageDifference = first[0] - second[0];
        double salaryDifference = first[1] - second[1];

        return Math.sqrt(
                ageDifference * ageDifference
                + salaryDifference * salaryDifference
        );
    }

    private static class ModelResult {

        private final int k;
        private final int[] assignments;
        private final int[] clusterCounts;
        private final int iterations;
        private double silhouetteScore;

        private ModelResult(
                int k,
                int[] assignments,
                int[] clusterCounts,
                int iterations) {

            this.k = k;
            this.assignments = assignments;
            this.clusterCounts = clusterCounts;
            this.iterations = iterations;
        }
    }
}