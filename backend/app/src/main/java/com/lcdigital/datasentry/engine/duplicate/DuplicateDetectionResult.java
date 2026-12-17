package com.lcdigital.datasentry.engine.duplicate;

public class DuplicateDetectionResult {

    private final int duplicateRecords;
    private final int duplicateCustomerIds;

    public DuplicateDetectionResult(int duplicateRecords, int duplicateCustomerIds) {
        this.duplicateRecords = duplicateRecords;
        this.duplicateCustomerIds = duplicateCustomerIds;
    }

    public int getDuplicateRecords() {
        return duplicateRecords;
    }

    public int getDuplicateCustomerIds() {
        return duplicateCustomerIds;
    }
}