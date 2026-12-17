package com.lcdigital.datasentry.engine.cleaning;

import java.util.List;

public class DataQualityAnalyzer {

    public DataQualityResult analyze(List<String[]> records) {

        if (records == null || records.size() < 2) {
            System.out.println("No customer records available for analysis.");

            return new DataQualityResult(
                    0, 0, 0, 0, 0, 0
            );
        }

        String[] headings = records.get(0);

        int ageColumn = -1;
        int salaryColumn = -1;

        for (int i = 0; i < headings.length; i++) {

            if (headings[i].trim().equalsIgnoreCase("Age")) {
                ageColumn = i;
            }

            if (headings[i].trim().equalsIgnoreCase("Salary")) {
                salaryColumn = i;
            }
        }

        int missingValues = 0;
        int invalidAges = 0;
        int invalidSalaries = 0;
        int totalCells = 0;

        for (int row = 1; row < records.size(); row++) {

            String[] record = records.get(row);

            for (int column = 0; column < headings.length; column++) {

                totalCells++;

                if (column >= record.length ||
                    record[column].trim().isEmpty()) {

                    missingValues++;
                }
            }

            if (ageColumn >= 0 && ageColumn < record.length) {

                String ageValue = record[ageColumn].trim();

                if (!ageValue.isEmpty()) {
                    try {
                        int age = Integer.parseInt(ageValue);

                        if (age < 0 || age > 120) {
                            invalidAges++;
                        }

                    } catch (NumberFormatException e) {
                        invalidAges++;
                    }
                }
            }

            if (salaryColumn >= 0 && salaryColumn < record.length) {

                String salaryValue = record[salaryColumn].trim();

                if (!salaryValue.isEmpty()) {
                    try {
                        double salary = Double.parseDouble(salaryValue);

                        if (!Double.isFinite(salary) || salary < 0) {
                            invalidSalaries++;
                        }

                    } catch (NumberFormatException e) {
                        invalidSalaries++;
                    }
                }
            }
        }

        int totalIssues =
                missingValues + invalidAges + invalidSalaries;

        double qualityScore = totalCells == 0
                ? 0
                : Math.max(
                        0,
                        100.0 - (totalIssues * 100.0 / totalCells)
                );

        System.out.println("\n========== DATA QUALITY REPORT ==========");
        System.out.println("Missing Values: " + missingValues);
        System.out.println("Invalid Ages: " + invalidAges);
        System.out.println("Invalid Salaries: " + invalidSalaries);
        System.out.println("Total Data Issues: " + totalIssues);
        System.out.printf(
                "Data Quality Score: %.2f%%%n",
                qualityScore
        );
        System.out.println("==========================================");

        return new DataQualityResult(
                missingValues,
                invalidAges,
                invalidSalaries,
                totalIssues,
                totalCells,
                qualityScore
        );
    }
}