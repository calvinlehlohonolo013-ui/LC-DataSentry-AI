package com.lcdigital.datasentry.engine.cleaning;

public class DataQualityResult {

    private final int missingValues;
    private final int invalidAges;
    private final int invalidSalaries;
    private final int totalIssues;
    private final int totalCells;
    private final double qualityScore;

    public DataQualityResult(
            int missingValues,
            int invalidAges,
            int invalidSalaries,
            int totalIssues,
            int totalCells,
            double qualityScore) {

        this.missingValues = missingValues;
        this.invalidAges = invalidAges;
        this.invalidSalaries = invalidSalaries;
        this.totalIssues = totalIssues;
        this.totalCells = totalCells;
        this.qualityScore = qualityScore;
    }

    public int getMissingValues() {
        return missingValues;
    }

    public int getInvalidAges() {
        return invalidAges;
    }

    public int getInvalidSalaries() {
        return invalidSalaries;
    }

    public int getTotalIssues() {
        return totalIssues;
    }

    public int getTotalCells() {
        return totalCells;
    }

    public double getQualityScore() {
        return qualityScore;
    }
}