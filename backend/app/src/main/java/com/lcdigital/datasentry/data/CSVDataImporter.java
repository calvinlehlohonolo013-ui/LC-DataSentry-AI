package com.lcdigital.datasentry.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class CSVDataImporter {

    public List<String[]> importCSV(String filePath) throws IOException {

        List<String[]> records = new ArrayList<>();
        Path path = Path.of(filePath);

        if (!Files.exists(path)) {
            throw new IOException("CSV file does not exist: " + filePath);
        }

        try (BufferedReader reader = Files.newBufferedReader(path)) {

            StringBuilder record = new StringBuilder();
            String line;
            boolean insideQuotes = false;

            while ((line = reader.readLine()) != null) {

                if (record.length() > 0) {
                    record.append("\n");
                }

                record.append(line);
                insideQuotes = updateQuoteState(line, insideQuotes);

                if (!insideQuotes) {

                    String completeRecord = record.toString();

                    if (!completeRecord.trim().isEmpty()) {
                        records.add(parseCSVRecord(completeRecord));
                    }

                    record.setLength(0);
                }
            }

            if (record.length() > 0) {
                throw new IOException("CSV file contains an unclosed quotation mark.");
            }
        }

        if (records.isEmpty()) {
            throw new IOException("The CSV file is empty.");
        }

        return records;
    }

    private boolean updateQuoteState(String line, boolean insideQuotes) {

        for (int i = 0; i < line.length(); i++) {

            if (line.charAt(i) == '"') {

                if (insideQuotes && i + 1 < line.length()
                        && line.charAt(i + 1) == '"') {
                    i++;
                } else {
                    insideQuotes = !insideQuotes;
                }
            }
        }

        return insideQuotes;
    }

    private String[] parseCSVRecord(String line) throws IOException {

        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();

        boolean insideQuotes = false;
        boolean quoteClosed = false;

        for (int i = 0; i < line.length(); i++) {

            char current = line.charAt(i);

            if (insideQuotes) {

                if (current == '"') {

                    if (i + 1 < line.length()
                            && line.charAt(i + 1) == '"') {
                        value.append('"');
                        i++;
                    } else {
                        insideQuotes = false;
                        quoteClosed = true;
                    }

                } else {
                    value.append(current);
                }

            } else {

                if (current == ',') {
                    values.add(value.toString());
                    value.setLength(0);
                    quoteClosed = false;

                } else if (current == '"' && value.length() == 0
                        && !quoteClosed) {
                    insideQuotes = true;

                } else if (quoteClosed && !Character.isWhitespace(current)) {
                    throw new IOException("Unexpected character after closing quotation mark.");
                } else {
                    value.append(current);
                }
            }
        }

        if (insideQuotes) {
            throw new IOException("CSV record contains an unclosed quotation mark.");
        }

        values.add(value.toString());
        return values.toArray(new String[0]);
    }

    public void displayDatasetInformation(List<String[]> records) {

        String[] headings = records.get(0);

        System.out.println("\n========== DATASET INFORMATION ==========");
        System.out.println("Total Rows: " + (records.size() - 1));
        System.out.println("Total Columns: " + headings.length);

        System.out.println("\nColumn Headings:");

        for (String heading : headings) {
            System.out.println("- " + heading.trim());
        }

        System.out.println("=========================================");
    }
}