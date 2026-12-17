package com.lcdigital.datasentry.engine.report;

import com.lcdigital.datasentry.engine.duplicate.DuplicateDetectionResult;
import com.lcdigital.datasentry.engine.anomaly.AnomalyDetectionResult;
import com.lcdigital.datasentry.ml.CustomerSegmentationResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class HTMLReportGenerator {

    public void generateReport(
            List<String[]> records,
            DuplicateDetectionResult duplicateResult,
            AnomalyDetectionResult anomalyResult,
            CustomerSegmentationResult segmentationResult) throws IOException {

        if (records == null || records.isEmpty()) {
            System.out.println("Cannot generate report: Dataset is empty.");
            return;
        }

        StringBuilder html = new StringBuilder();

        int totalRows = records.size() - 1;
        int totalColumns = records.get(0).length;

        String generatedDate = LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("dd MMMM yyyy HH:mm:ss")
        );

        int missingValues = 0;
        int invalidAges = 0;
        int invalidSalaries = 0;

        String[] headings = records.get(0);

        int ageIndex = findColumn(headings, "Age");
        int salaryIndex = findColumn(headings, "Salary");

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
        }

        int totalIssues = missingValues + invalidAges + invalidSalaries;

        int totalCells = totalRows * totalColumns;

        double qualityScore = totalCells == 0
                ? 0
                : Math.max(0, 100.0 - (totalIssues * 100.0 / totalCells));

        html.append("<!DOCTYPE html>");
        html.append("<html lang='en'><head>");
        html.append("<meta charset='UTF-8'>");
        html.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        html.append("<title>LC DataSentry AI Report</title>");

        html.append("<style>");
        html.append("*{box-sizing:border-box}");
        html.append("body{margin:0;background:#eef2f7;color:#172033;font-family:Arial,sans-serif}");
        html.append(".header{background:#101827;color:white;padding:35px 7%}");
        html.append(".header h1{margin:0;font-size:30px}");
        html.append(".header p{color:#aab8ce}");
        html.append(".container{max-width:1100px;margin:30px auto;padding:0 20px}");
        html.append(".card{background:white;padding:24px;border-radius:12px;margin-bottom:20px;box-shadow:0 3px 12px #0000000b}");
        html.append(".stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:15px}");
        html.append(".stat{background:#f3f6fb;padding:20px;border-radius:10px}");
        html.append(".stat h2{color:#2563eb;font-size:28px;margin:8px 0}");
        html.append("h2{font-size:21px}");
        html.append("table{width:100%;border-collapse:collapse}");
        html.append("th,td{text-align:left;padding:12px;border-bottom:1px solid #e5eaf1}");
        html.append("th{background:#f3f6fb}");
        html.append(".score{color:#15803d;font-weight:bold}");
        html.append(".footer{text-align:center;padding:25px;color:#64748b}");
        html.append(".brand{color:#60a5fa;font-weight:bold}");
        html.append("@media(max-width:600px){.header h1{font-size:24px}.card{padding:16px}table{font-size:13px}}");
        html.append("@media print{body{background:white}.card{box-shadow:none;border:1px solid #ddd}.header{background:#101827!important;print-color-adjust:exact}}");
        html.append("</style></head><body>");

        html.append("<header class='header'>");
        html.append("<h1>LC DataSentry AI</h1>");
        html.append("<p>AI-Powered Data Intelligence Report</p>");
        html.append("<p>Developed by <span class='brand'>LC DIGITAL</span></p>");
        html.append("</header>");

        html.append("<main class='container'>");

        html.append("<section class='card'>");
        html.append("<h2>Analysis Overview</h2>");
        html.append("<p><strong>Generated:</strong> ")
                .append(escapeHtml(generatedDate)).append("</p>");
        html.append("<p><strong>Dataset:</strong> Customer Dataset</p>");
        html.append("<p><strong>Analysis engine:</strong> LC DataSentry AI 1.0.0</p>");
        html.append("</section>");

        html.append("<section class='card'>");
        html.append("<h2>Dataset Summary</h2>");
        html.append("<div class='stats'>");

        addStat(html, "Total Rows", String.valueOf(totalRows));
        addStat(html, "Total Columns", String.valueOf(totalColumns));
        addStat(html, "Missing Values", String.valueOf(missingValues));
        addStat(html, "Data Quality", String.format("%.2f%%", qualityScore));

        html.append("</div></section>");

        html.append("<section class='card'>");
        html.append("<h2>Data Quality Analysis</h2>");
        html.append("<table><tr><th>Metric</th><th>Detected Issues</th></tr>");

        addTableRow(html, "Missing Values", missingValues);
        addTableRow(html, "Invalid Ages", invalidAges);
        addTableRow(html, "Invalid Salaries", invalidSalaries);
        addTableRow(html, "Total Data Issues", totalIssues);

        html.append("</table>");
        html.append("<p class='score'>Data Quality Score: ")
                .append(String.format("%.2f%%", qualityScore))
                .append("</p></section>");

        html.append("<section class='card'>");
        html.append("<h2>Duplicate Detection Results</h2>");
        html.append("<table><tr><th>Metric</th><th>Detected</th></tr>");
        addTableRow(html, "Duplicate Records", duplicateResult.getDuplicateRecords());
        addTableRow(html, "Duplicate Customer IDs", duplicateResult.getDuplicateCustomerIds());
        html.append("</table>");
        html.append("</section>");

        html.append("<section class='card'>");
        html.append("<h2>Statistical Anomaly Detection</h2>");
        html.append("<table><tr><th>Metric</th><th>Result</th></tr>");

        addTableRow(html, "Negative Salaries (Invalid)", anomalyResult.getNegativeSalaries());
        addTableRow(html, "Other Invalid Salary Values", anomalyResult.getInvalidSalaries());
        addTableRow(html, "Valid Salaries Analysed", anomalyResult.getValidSalaries());
        addTableRow(html, "Statistical Anomalies", anomalyResult.getStatisticalAnomalies());

        if (anomalyResult.isEnoughData()) {
            html.append("<tr><td>Q1</td><td>")
                    .append(String.format("R%.2f", anomalyResult.getQ1()))
                    .append("</td></tr>");

            html.append("<tr><td>Q3</td><td>")
                    .append(String.format("R%.2f", anomalyResult.getQ3()))
                    .append("</td></tr>");

            html.append("<tr><td>IQR</td><td>")
                    .append(String.format("R%.2f", anomalyResult.getIqr()))
                    .append("</td></tr>");

            html.append("<tr><td>Lower Threshold</td><td>")
                    .append(String.format("R%.2f", anomalyResult.getLowerLimit()))
                    .append("</td></tr>");

            html.append("<tr><td>Upper Threshold</td><td>")
                    .append(String.format("R%.2f", anomalyResult.getUpperLimit()))
                    .append("</td></tr>");
        } else {
            html.append("<tr><td colspan='2'>Insufficient data for statistical analysis.</td></tr>");
        }

        html.append("</table>");
        html.append("</section>");

        html.append("<section class='card'>");
        html.append("<h2>Customer Segmentation Results</h2>");

        if (segmentationResult != null
                && segmentationResult.isTrainingSuccessful()) {

            html.append("<p><strong>Algorithm:</strong> K-Means Clustering</p>");

            html.append("<table><tr><th>Training Metric</th><th>Result</th></tr>");

            addTableRow(html, "Valid Unique Customers",
                    segmentationResult.getValidCustomers());

            addTableRow(html, "Invalid Records Skipped",
                    segmentationResult.getInvalidRecords());

            addTableRow(html, "Duplicate-ID Records Excluded",
                    segmentationResult.getDuplicateRecordsSkipped());

            addTableRow(html, "Number of Clusters",
                    segmentationResult.getNumberOfClusters());

            addTableRow(html, "Training Iterations",
                    segmentationResult.getTrainingIterations());

            addTableRow(html, "Silhouette Score",
                    segmentationResult.getSilhouetteScore());

            html.append("</table>");

            html.append("<h3>Customer Segment Assignments</h3>");
            html.append("<table>");
            html.append("<tr><th>Customer</th><th>Age</th><th>Salary</th><th>Segment</th></tr>");

            for (CustomerSegmentationResult.CustomerSegment customer
                    : segmentationResult.getCustomers()) {

                html.append("<tr><td>")
                        .append(escapeHtml(customer.getName()))
                        .append("</td><td>")
                        .append(String.format("%.0f", customer.getAge()))
                        .append("</td><td>")
                        .append(String.format("R%.2f", customer.getSalary()))
                        .append("</td><td>Segment ")
                        .append(customer.getSegment())
                        .append("</td></tr>");
            }

            html.append("</table>");

            html.append("<h3>Cluster Summary</h3>");
            html.append("<table><tr><th>Segment</th><th>Customers</th></tr>");

            int[] clusterCounts = segmentationResult.getClusterCounts();

            for (int i = 0; i < clusterCounts.length; i++) {
                html.append("<tr><td>Segment ")
                        .append(i + 1)
                        .append("</td><td>")
                        .append(clusterCounts[i])
                        .append("</td></tr>");
            }

            html.append("</table>");

        } else {
            html.append("<p>Customer segmentation could not be completed.</p>");
            html.append("<p>The dataset may not contain enough valid unique customers for training.</p>");
        }

        html.append("</section>");
        html.append("<section class='card'>");
        html.append("<h2>Customer Dataset Preview</h2>");
        html.append("<table><tr>");

        for (String heading : headings) {
            html.append("<th>").append(escapeHtml(heading)).append("</th>");
        }

        html.append("</tr>");

        int previewLimit = Math.min(records.size(), 11);

        for (int i = 1; i < previewLimit; i++) {
            html.append("<tr>");

            String[] row = records.get(i);

            for (int j = 0; j < headings.length; j++) {
                String value = j < row.length ? row[j] : "";
                html.append("<td>").append(escapeHtml(value)).append("</td>");
            }

            html.append("</tr>");
        }

        html.append("</table>");
        html.append("<p>Showing up to 10 customer records.</p>");
        html.append("</section>");

        html.append("<section class='card'>");
        html.append("<h2>Recommendations</h2><ul>");

        if (missingValues > 0) {
            html.append("<li>Complete missing customer information.</li>");
        }

        if (invalidAges > 0) {
            html.append("<li>Verify invalid customer ages.</li>");
        }

        if (invalidSalaries > 0) {
            html.append("<li>Investigate negative or invalid salaries.</li>");
        }

        if (duplicateResult.getDuplicateRecords() > 0 ||
            duplicateResult.getDuplicateCustomerIds() > 0) {
            html.append("<li>Review duplicate customer records and Customer IDs.</li>");
        }

        if (anomalyResult.getNegativeSalaries() > 0
                || anomalyResult.getInvalidSalaries() > 0) {
            html.append("<li>Investigate invalid salary values identified during anomaly analysis.</li>");
        }

        if (anomalyResult.getStatisticalAnomalies() > 0) {
            html.append("<li>Investigate statistically unusual salary values.</li>");
        }

        if (totalIssues == 0) {
            html.append("<li>No immediate data quality corrections required.</li>");
        }

        html.append("</ul></section>");

        html.append("</main>");

        html.append("<footer class='footer'>");
        html.append("LC DIGITAL | Websites | Apps | Digital Solutions");
        html.append("<br>LC DataSentry AI - Automated Data Intelligence");
        html.append("</footer>");

        html.append("</body></html>");

        Path reportDirectory = Paths.get("reports");
        Files.createDirectories(reportDirectory);

        Path reportFile = reportDirectory.resolve("LC_DataSentry_AI_Report.html");

        Files.writeString(reportFile, html.toString(), StandardCharsets.UTF_8);

        System.out.println();
        System.out.println("========== HTML REPORT GENERATOR ==========");
        System.out.println("Report generated successfully.");
        System.out.println("Location: " + reportFile.toAbsolutePath());
        System.out.println("===========================================");
    }

    private int findColumn(String[] headings, String columnName) {
        for (int i = 0; i < headings.length; i++) {
            if (headings[i].trim().equalsIgnoreCase(columnName)) {
                return i;
            }
        }
        return -1;
    }

    private void addStat(StringBuilder html, String label, String value) {
        html.append("<div class='stat'><p>")
                .append(escapeHtml(label))
                .append("</p><h2>")
                .append(escapeHtml(value))
                .append("</h2></div>");
    }

    private void addTableRow(StringBuilder html, String label, double value) {
        html.append("<tr><td>")
                .append(escapeHtml(label))
                .append("</td><td>")
                .append(String.format("%.4f", value))
                .append("</td></tr>");
    }

    private void addTableRow(StringBuilder html, String label, int value) {
        html.append("<tr><td>")
                .append(escapeHtml(label))
                .append("</td><td>")
                .append(value)
                .append("</td></tr>");
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }

        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}