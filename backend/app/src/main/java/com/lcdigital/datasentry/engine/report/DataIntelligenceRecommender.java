package com.lcdigital.datasentry.engine.report;

import java.util.List;

public class DataIntelligenceRecommender {

    public void generateRecommendations(List<String[]> records) {

        System.out.println();
        System.out.println("========== DATA INTELLIGENCE RECOMMENDATIONS ==========");

        if (records == null || records.size() < 2) {
            System.out.println("No customer records available for recommendations.");
            return;
        }

        String[] headings = records.get(0);

        int ageIndex = findColumn(headings, "Age");
        int salaryIndex = findColumn(headings, "Salary");
        int customerIdIndex = findColumn(headings, "CustomerID");

        int missingValues = 0;
        int invalidAges = 0;
        int invalidSalaries = 0;
        int duplicateIds = 0;

        java.util.Set<String> customerIds = new java.util.HashSet<>();

        for (int i = 1; i < records.size(); i++) {

            String[] row = records.get(i);

            for (int j = 0; j < headings.length; j++) {
                if (j >= row.length || row[j].trim().isEmpty()) {
                    missingValues++;
                }
            }

            if (ageIndex >= 0 && ageIndex < row.length) {
                try {
                    int age = Integer.parseInt(row[ageIndex].trim());

                    if (age < 0 || age > 120) {
                        invalidAges++;
                    }

                } catch (NumberFormatException e) {
                    if (!row[ageIndex].trim().isEmpty()) {
                        invalidAges++;
                    }
                }
            }

            if (salaryIndex >= 0 && salaryIndex < row.length) {
                try {
                    double salary = Double.parseDouble(row[salaryIndex].trim());

                    if (!Double.isFinite(salary) || salary < 0) {
                        invalidSalaries++;
                    }

                } catch (NumberFormatException e) {
                    if (!row[salaryIndex].trim().isEmpty()) {
                        invalidSalaries++;
                    }
                }
            }

            if (customerIdIndex >= 0 && customerIdIndex < row.length) {
                String id = row[customerIdIndex].trim().toLowerCase();

                if (!id.isEmpty() && !customerIds.add(id)) {
                    duplicateIds++;
                }
            }
        }

        int recommendationCount = 0;

        if (missingValues > 0) {
            recommendationCount++;
            System.out.println("RECOMMENDATION: Complete missing customer information.");
            System.out.println("Affected values: " + missingValues);
        }

        if (invalidAges > 0) {
            recommendationCount++;
            System.out.println("RECOMMENDATION: Verify invalid customer ages.");
            System.out.println("Invalid age values: " + invalidAges);
        }

        if (invalidSalaries > 0) {
            recommendationCount++;
            System.out.println("RECOMMENDATION: Investigate negative or invalid salaries.");
            System.out.println("Invalid salary values: " + invalidSalaries);
        }

        if (duplicateIds > 0) {
            recommendationCount++;
            System.out.println("RECOMMENDATION: Review repeated Customer IDs.");
            System.out.println("Repeated IDs: " + duplicateIds);
        }

        if (recommendationCount == 0) {
            System.out.println("No immediate data quality recommendations.");
        }

        System.out.println();
        System.out.println("Total Recommendations: " + recommendationCount);
        System.out.println("========================================================");
    }

    private int findColumn(String[] headings, String columnName) {

        for (int i = 0; i < headings.length; i++) {
            if (headings[i].trim().equalsIgnoreCase(columnName)) {
                return i;
            }
        }

        return -1;
    }
}