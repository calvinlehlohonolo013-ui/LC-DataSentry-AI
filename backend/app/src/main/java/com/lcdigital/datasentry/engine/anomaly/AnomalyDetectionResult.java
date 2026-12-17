package com.lcdigital.datasentry.engine.anomaly;

public class AnomalyDetectionResult {

    private final int negativeSalaries;
    private final int invalidSalaries;
    private final int validSalaries;
    private final double q1;
    private final double q3;
    private final double iqr;
    private final double lowerLimit;
    private final double upperLimit;
    private final int statisticalAnomalies;
    private final boolean enoughData;

    public AnomalyDetectionResult(
            int negativeSalaries,
            int invalidSalaries,
            int validSalaries,
            double q1,
            double q3,
            double iqr,
            double lowerLimit,
            double upperLimit,
            int statisticalAnomalies,
            boolean enoughData) {

        this.negativeSalaries = negativeSalaries;
        this.invalidSalaries = invalidSalaries;
        this.validSalaries = validSalaries;
        this.q1 = q1;
        this.q3 = q3;
        this.iqr = iqr;
        this.lowerLimit = lowerLimit;
        this.upperLimit = upperLimit;
        this.statisticalAnomalies = statisticalAnomalies;
        this.enoughData = enoughData;
    }

    public int getNegativeSalaries() {
        return negativeSalaries;
    }

    public int getInvalidSalaries() {
        return invalidSalaries;
    }

    public int getValidSalaries() {
        return validSalaries;
    }

    public double getQ1() {
        return q1;
    }

    public double getQ3() {
        return q3;
    }

    public double getIqr() {
        return iqr;
    }

    public double getLowerLimit() {
        return lowerLimit;
    }

    public double getUpperLimit() {
        return upperLimit;
    }

    public int getStatisticalAnomalies() {
        return statisticalAnomalies;
    }

    public boolean isEnoughData() {
        return enoughData;
    }
}