package com.lcdigital.datasentry.engine.duplicate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Arrays;
import java.util.stream.Collectors;

public class DuplicateDetector {

    public DuplicateDetectionResult detectDuplicates(List<String[]> records) {

        if (records == null || records.size() < 2) {
            System.out.println("Not enough records for duplicate detection.");
            return new DuplicateDetectionResult(0, 0);
        }

        String[] headings = records.get(0);
        int customerIdColumn = -1;

        for (int i = 0; i < headings.length; i++) {
            if (headings[i].trim().equalsIgnoreCase("CustomerID")) {
                customerIdColumn = i;
                break;
            }
        }

        Set<String> uniqueRecords = new HashSet<>();
        Set<String> uniqueCustomerIds = new HashSet<>();

        int duplicateRecords = 0;
        int duplicateCustomerIds = 0;

        for (int i = 1; i < records.size(); i++) {

            String[] record = records.get(i);

            String recordKey = Arrays.stream(record)
                    .map(value -> value.trim().toLowerCase())
                    .collect(Collectors.joining("|"));

            if (!uniqueRecords.add(recordKey)) {
                duplicateRecords++;
            }

            if (customerIdColumn >= 0 &&
                customerIdColumn < record.length) {

                String customerId = record[customerIdColumn].trim();

                if (!customerId.isEmpty() &&
                    !uniqueCustomerIds.add(customerId.toLowerCase())) {
                    duplicateCustomerIds++;
                }
            }
        }

        System.out.println("\n========== DUPLICATE DETECTION ==========");
        System.out.println("Duplicate Records: " + duplicateRecords);
        System.out.println("Duplicate Customer IDs: " + duplicateCustomerIds);

        if (duplicateRecords == 0 && duplicateCustomerIds == 0) {
            System.out.println("Result: No duplicates detected.");
        } else {
            System.out.println("Result: Duplicate data requires attention.");
        }

        System.out.println("=========================================");

        return new DuplicateDetectionResult(
                duplicateRecords,
                duplicateCustomerIds
        );
    }
}