package com.lcdigital.datasentry.engine.anomaly;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AnomalyDetector {

    public AnomalyDetectionResult detectSalaryAnomalies(
            List<String[]> records) {

        System.out.println("\n========== ANOMALY DETECTION ==========");

        if (records == null || records.size() < 2
                || records.get(0) == null) {

            System.out.println("No customer records available.");
            return emptyResult();
        }

        String[] headings = records.get(0);
        int salaryColumn = -1;

        for (int i = 0; i < headings.length; i++) {
            if (headings[i] != null
                    && headings[i].trim().equalsIgnoreCase("Salary")) {
                salaryColumn = i;
                break;
            }
        }

        if (salaryColumn == -1) {
            System.out.println("Salary column not found.");
            return emptyResult();
        }

        List<Double> validSalaries = new ArrayList<>();

        int negativeSalaries = 0;
        int invalidSalaries = 0;

        for (int i = 1; i < records.size(); i++) {

            String[] record = records.get(i);

            if (record == null || salaryColumn >= record.length
                    || record[salaryColumn] == null) {
                invalidSalaries++;
                continue;
            }

            try {
                String value = record[salaryColumn].trim();

                if (value.isEmpty()) {
                    invalidSalaries++;
                    continue;
                }

                double salary = Double.parseDouble(value);

                if (!Double.isFinite(salary)) {
                    invalidSalaries++;
                } else if (salary < 0) {
                    negativeSalaries++;
                } else {
                    validSalaries.add(salary);
                }

            } catch (NumberFormatException e) {
                invalidSalaries++;
            }
        }

        System.out.println("Negative salaries (invalid): "
                + negativeSalaries);
        System.out.println("Other invalid salary values: "
                + invalidSalaries);
        System.out.println("Valid salaries for statistical analysis: "
                + validSalaries.size());

        if (validSalaries.size() < 4) {

            System.out.println(
                    "Not enough valid salaries for statistical analysis.");
            System.out.println("=======================================");

            return new AnomalyDetectionResult(
                    negativeSalaries,
                    invalidSalaries,
                    validSalaries.size(),
                    0, 0, 0, 0, 0,
                    0,
                    false
            );
        }

        List<Double> sorted = new ArrayList<>(validSalaries);
        Collections.sort(sorted);

        double q1 = median(sorted.subList(0, sorted.size() / 2));

        int middle = sorted.size() / 2;

        List<Double> upperHalf = sorted.size() % 2 == 0
                ? sorted.subList(middle, sorted.size())
                : sorted.subList(middle + 1, sorted.size());

        double q3 = median(upperHalf);

        double iqr = q3 - q1;

        double lowerLimit = q1 - (1.5 * iqr);
        double upperLimit = q3 + (1.5 * iqr);

        System.out.printf("Q1: R%.2f%n", q1);
        System.out.printf("Q3: R%.2f%n", q3);
        System.out.printf("IQR: R%.2f%n", iqr);
        System.out.printf("Lower Threshold: R%.2f%n", lowerLimit);
        System.out.printf("Upper Threshold: R%.2f%n", upperLimit);

        int anomalies = 0;

        System.out.println("\nSTATISTICAL SALARY ANOMALIES:");

        for (int i = 1; i < records.size(); i++) {

            String[] record = records.get(i);

            if (record == null || salaryColumn >= record.length
                    || record[salaryColumn] == null) {
                continue;
            }

            try {
                double salary = Double.parseDouble(
                        record[salaryColumn].trim());

                if (Double.isFinite(salary) && salary >= 0
                        && (salary < lowerLimit || salary > upperLimit)) {

                    anomalies++;

                    String customer = record.length > 1
                            ? record[1]
                            : "Unknown";

                    System.out.printf(
                            "ANOMALY: Customer %s has salary R%.2f%n",
                            customer,
                            salary
                    );
                }

            } catch (NumberFormatException e) {
                // Invalid values are excluded from statistical analysis.
            }
        }

        System.out.println("Statistical anomalies detected: " + anomalies);

        if (anomalies == 0) {
            System.out.println("No unusual valid salaries detected.");
        }

        System.out.println("=======================================");

        return new AnomalyDetectionResult(
                negativeSalaries,
                invalidSalaries,
                validSalaries.size(),
                q1,
                q3,
                iqr,
                lowerLimit,
                upperLimit,
                anomalies,
                true
        );
    }

    private double median(List<Double> values) {

        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);

        int size = sorted.size();

        if (size == 0) {
            return 0;
        }

        if (size % 2 == 0) {
            return (sorted.get(size / 2 - 1)
                    + sorted.get(size / 2)) / 2.0;
        }

        return sorted.get(size / 2);
    }

    private AnomalyDetectionResult emptyResult() {
        return new AnomalyDetectionResult(
                0, 0, 0,
                0, 0, 0, 0, 0,
                0,
                false
        );
    }
}