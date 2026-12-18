// LC DATA SENTRY AI
// Live dashboard and feature workspaces.
// Developed by LC DIGITAL.

const API_BASE_URL = "https://lc-datasentry-ai-api.onrender.com";

const sidebar = document.getElementById("sidebar");
const menuToggle = document.getElementById("menuToggle");
const pageHeading = document.getElementById("pageHeading");
const breadcrumbPage = document.getElementById("breadcrumbPage");
const pageContent = document.getElementById("pageContent");

const dashboardMarkup = pageContent.innerHTML;

let uploadedDataset = null;
let latestAnalysis = null;
let dashboardData = null;
let datasetData = [];
let activeConversationId = null;

const pageInformation = {
    dashboard: ["Dashboard", "Your live data intelligence overview."],
    datasets: ["My Datasets", "Manage and inspect your uploaded datasets."],
    analysis: ["Data Analysis", "Upload datasets and run data quality analysis."],
    anomalies: ["Anomaly Detection", "Investigate unusual patterns in your data."],
    "machine-learning": ["Machine Learning", "Run and explore machine learning algorithms."],
    reports: ["Reports", "Review and export your analysis reports."],
    assistant: ["AI Assistant", "Ask questions about your analysed datasets."],
    audit: ["Audit Logs", "Review recorded account activity."],
    subscriptions: ["Subscriptions", "Explore available account plans."]
};

function escapeHtml(value) {
    return String(value ?? "").replace(/[&<>"']/g, character => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;"
    })[character]);
}

function formatNumber(value) {
    if (value === null || value === undefined || value === "") return "—";
    const number = Number(value);
    return Number.isFinite(number) ? number.toLocaleString() : "—";
}

function formatDate(value) {
    if (!value) return "—";
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

function getAuthToken() {
    return sessionStorage.getItem("datasentry_token")
        || sessionStorage.getItem("token")
        || sessionStorage.getItem("authToken");
}

async function authenticatedRequest(url, options = {}) {
    const token = getAuthToken();

    if (!token) {
        throw new Error("Your session has expired. Please log in again.");
    }

    const headers = {
        Accept: "application/json",
        Authorization: `Bearer ${token}`,
        ...(options.headers || {})
    };

    const response = await fetch(url, {
        ...options,
        headers
    });

    const responseText = await response.text();
    let data = {};

    try {
        data = responseText ? JSON.parse(responseText) : {};
    } catch {
        data = { message: responseText };
    }

    if (!response.ok) {
        throw new Error(
            data.message ||
            data.error ||
            `Request failed with HTTP ${response.status}.`
        );
    }

    return data;
}

function pageShell(title, description, content) {
    return `
        <div class="welcome-row">
            <div>
                <p class="eyebrow">LC DATA SENTRY AI WORKSPACE</p>
                <h2>${escapeHtml(title)}</h2>
                <p class="muted">${escapeHtml(description)}</p>
            </div>
        </div>
        ${content}
    `;
}

function panel(title, description, content, extraClass = "") {
    return `
        <article class="panel ${extraClass}" style="margin-top:22px">
            <div class="panel-heading">
                <div>
                    <h3>${escapeHtml(title)}</h3>
                    <p>${escapeHtml(description)}</p>
                </div>
            </div>
            ${content}
        </article>
    `;
}

function messageBox(message, type = "info") {
    const color = type === "error" ? "#dc6464" :
        type === "success" ? "#00a86b" : "var(--border-color,#555)";

    return `
        <div style="padding:14px;border:1px solid ${color};border-radius:10px;margin:14px 0">
            ${escapeHtml(message)}
        </div>
    `;
}

function actionButton(label, action, extra = "") {
    return `
        <button class="primary-button" type="button"
            data-action="${escapeHtml(action)}" ${extra}>
            ${escapeHtml(label)}
        </button>
    `;
}

function navigateTo(page) {
    const information = pageInformation[page];
    if (!information) return;

    pageHeading.textContent = information[0];
    breadcrumbPage.textContent = information[0];

    document.querySelectorAll(".nav-item").forEach(button => {
        button.classList.toggle("active", button.dataset.page === page);
    });

    pageContent.innerHTML = "";

    if (page === "dashboard") {
        pageContent.innerHTML = dashboardMarkup;
        initializeUpload();
        initializeDashboardButtons();
        loadDashboard();
    } else if (page === "datasets") {
        renderDatasetsPage();
    } else if (page === "analysis") {
        renderAnalysisPage();
    } else if (page === "anomalies") {
        renderAnomaliesPage();
    } else if (page === "machine-learning") {
        renderMachineLearningPage();
    } else if (page === "reports") {
        renderReportsPage();
    } else if (page === "assistant") {
        renderAssistantPage();
    } else if (page === "audit") {
        renderAuditPage();
    } else if (page === "subscriptions") {
        renderSubscriptionsPage();
    }

    sidebar?.classList.remove("open");
}

document.querySelectorAll(".nav-item").forEach(button => {
    button.addEventListener("click", () => navigateTo(button.dataset.page));
});

if (menuToggle && sidebar) {
    menuToggle.addEventListener("click", () => {
        sidebar.classList.toggle("open");
    });
}

async function checkApiHealth() {
    const status = document.getElementById("apiStatus");
    if (!status) return;

    try {
        const response = await fetch(`${API_BASE_URL}/api/health`);
        if (!response.ok) throw new Error("API unavailable");

        const result = await response.json();
        status.textContent = result.status === "UP"
            ? "API connected"
            : "API unavailable";
    } catch {
        status.textContent = "API offline";
    }
}

// ------------------------------------------------------------
// DASHBOARD
// ------------------------------------------------------------

async function loadDashboard() {
    const notice = document.querySelector(".demo-notice");
    const table = document.getElementById("datasetTable");

    if (table) {
        table.innerHTML = `
            <tr><td colspan="4">Loading your account datasets...</td></tr>
        `;
    }

    const results = await Promise.allSettled([
        authenticatedRequest(`${API_BASE_URL}/api/platform/dashboard`),
        authenticatedRequest(`${API_BASE_URL}/api/management/datasets`)
    ]);

    let dashboard = null;
    let datasets = [];
    const errors = [];

    if (results[0].status === "fulfilled") {
        dashboard = results[0].value;
        dashboardData = dashboard;
    } else {
        dashboardData = null;
        errors.push("Dashboard statistics could not be loaded.");
    }

    if (results[1].status === "fulfilled") {
        datasets = results[1].value.datasets || [];
        datasetData = datasets;
    } else {
        datasetData = [];
        errors.push("Your datasets could not be loaded.");
    }

    const analyses = dashboard?.recentAnalyses || [];

    updateDashboardStatistics(dashboard);
    updateDashboardDatasets(datasets, analyses);
    updateDashboardChart(analyses);
    updateDashboardQuality(analyses);

    if (notice) {
        notice.textContent = errors.length
            ? errors.join(" ")
            : "Live account information retrieved from LC DataSentry AI.";
    }
}
function updateDashboardStatistics(data) {
    const values = document.querySelectorAll(".stat-value");
    const footers = document.querySelectorAll(".stat-footer");

    const totalRecords = datasetData.reduce((sum, item) =>
        sum + (Number(item.rowCount) || 0), 0);

    const analyses = data?.recentAnalyses || [];

    const latest = analyses.find(item =>
        item.quality_score !== null &&
        item.quality_score !== undefined &&
        Number.isFinite(Number(item.quality_score))
    );

    const statistics = [
        data && data.datasets !== undefined
            ? formatNumber(data.datasets)
            : formatNumber(datasetData.length),
        formatNumber(totalRecords),
        data && data.anomalies !== undefined
            ? formatNumber(data.anomalies)
            : "—",
        latest ? Number(latest.quality_score).toFixed(2) + "%" : "—"
    ];

    values.forEach((element, index) => {
        if (index < statistics.length) {
            element.textContent = statistics[index];
        }
    });

    footers.forEach(element => {
        element.textContent = "Based on your account data";
    });
}
function updateDashboardDatasets(datasets, analyses = []) {
    const table = document.getElementById("datasetTable");
    if (!table) return;

    if (!datasets || datasets.length === 0) {
        table.innerHTML = `
            <tr><td colspan="4">No datasets uploaded yet. Upload your first CSV dataset.</td></tr>
        `;
        return;
    }

    table.innerHTML = datasets.slice(0, 5).map(dataset => {
        const datasetId = dataset.datasetId ?? dataset.dataset_id;

        const matchingAnalysis = analyses.find(item =>
            String(item.dataset_id ?? item.datasetId) === String(datasetId)
        );

        const quality = matchingAnalysis &&
            matchingAnalysis.quality_score !== null &&
            matchingAnalysis.quality_score !== undefined &&
            Number.isFinite(Number(matchingAnalysis.quality_score))
                ? Number(matchingAnalysis.quality_score).toFixed(2) + "%"
                : "—";

        return `
            <tr>
                <td>
                    <span class="file-icon">CSV</span>
                    ${escapeHtml(dataset.filename || "Unnamed dataset")}
                </td>
                <td>${formatNumber(dataset.rowCount)}</td>
                <td>${quality}</td>
                <td>${escapeHtml(dataset.uploadStatus || "UPLOADED")}</td>
            </tr>
        `;
    }).join("");
}
function updateDashboardChart(analyses) {
    const chart = document.getElementById("chartBars");
    if (!chart) return;

    if (!analyses.length) {
        chart.innerHTML = "<p>No analysis activity recorded yet.</p>";
        return;
    }

    const counts = {};

    analyses.forEach(item => {
        const date = item.completed_at
            ? new Date(item.completed_at).toLocaleDateString()
            : "Unknown";

        counts[date] = (counts[date] || 0) + 1;
    });

    const entries = Object.entries(counts).slice(0, 7).reverse();
    const maximum = Math.max(1, ...entries.map(item => item[1]));

    chart.innerHTML = entries.map(([date, count], index) => `
        <div class="bar-group">
            <div class="bar ${index % 2 === 0 ? "blue-bar" : "cyan-bar"}"
                style="height:${Math.max(5, count / maximum * 85)}%"></div>
            <small>${escapeHtml(date)}</small>
        </div>
    `).join("");
}

function updateDashboardQuality(analyses) {
    const qualityElement = document.querySelector(".quality-inner strong");
    const ring = document.querySelector(".quality-ring");
    const details = document.querySelector(".quality-details");

    const latest = (analyses || []).find(item =>
        item.quality_score !== null &&
        item.quality_score !== undefined &&
        Number.isFinite(Number(item.quality_score))
    );

    if (!latest) {
        if (qualityElement) qualityElement.textContent = "—";
        if (ring) {
            ring.style.background =
                "conic-gradient(#26384d 0% 100%)";
        }
        if (details) {
            details.textContent = "No completed analysis available yet.";
        }
        return;
    }

    const quality = Math.max(0, Math.min(100, Number(latest.quality_score)));

    if (qualityElement) {
        qualityElement.textContent = quality.toFixed(2) + "%";
    }

    if (ring) {
        ring.style.background =
            `conic-gradient(#22c55e 0% ${quality}%, #26384d ${quality}% 100%)`;
    }

    if (details) {
        details.textContent =
            `Latest analysis quality: ${quality.toFixed(2)}% | ` +
            `Missing: ${Number(latest.missing_values) || 0} | ` +
            `Invalid: ${Number(latest.invalid_values) || 0} | ` +
            `Duplicates: ${Number(latest.duplicate_records) || 0}`;
    }
}
function initializeDashboardButtons() {
    const shortcut = document.getElementById("uploadShortcut");

    shortcut?.addEventListener("click", () => {
        document.getElementById("uploadPanel")?.scrollIntoView({
            behavior: "smooth",
            block: "center"
        });
    });

    document.querySelectorAll("[data-go]").forEach(button => {
        button.addEventListener("click", () => navigateTo(button.dataset.go));
    });
}

// ------------------------------------------------------------
// CSV UPLOAD AND ANALYSIS
// ------------------------------------------------------------

function createAnalysisInterface() {
    const uploadPanel = document.getElementById("uploadPanel");
    const chooseButton = document.getElementById("chooseFileButton");

    if (!uploadPanel || !chooseButton) return;

    if (!document.getElementById("analyseDatasetButton")) {
        chooseButton.insertAdjacentHTML("afterend", `
            <button class="primary-button full-button"
                id="analyseDatasetButton" type="button" disabled
                style="margin-top:12px;opacity:.55">
                Analyse Dataset
            </button>
        `);
    }

    if (!document.getElementById("analysisResults")) {
        uploadPanel.insertAdjacentHTML("afterend", `
            <section class="panel" id="analysisResults"
                style="margin-top:24px;display:none">
                <p class="eyebrow">LC DATA SENTRY AI</p>
                <h2>Dataset Analysis Results</h2>
                <p id="analysisStatusText" class="muted">
                    Your analysis results will appear here.
                </p>
                <div id="analysisMetrics"
                    style="display:grid;grid-template-columns:repeat(auto-fit,minmax(145px,1fr));gap:14px;margin-top:22px">
                </div>
                <div id="analysisDetails" style="margin-top:20px"></div>
            </section>
        `);
    }
}

function setUploadFeedback(message) {
    const feedback = document.getElementById("uploadFeedback");
    if (feedback) feedback.textContent = message;
}

function enableAnalysisButton(enabled) {
    const button = document.getElementById("analyseDatasetButton");
    if (!button) return;

    button.disabled = !enabled;
    button.style.opacity = enabled ? "1" : ".55";
}

async function uploadDataset(file) {
    if (!file) return;

    if (!file.name.toLowerCase().endsWith(".csv")) {
        setUploadFeedback("Please select a CSV file.");
        return;
    }

    if (file.size > 20 * 1024 * 1024) {
        setUploadFeedback("The file exceeds the 20 MB upload limit.");
        return;
    }

    uploadedDataset = null;
    latestAnalysis = null;
    enableAnalysisButton(false);

    const results = document.getElementById("analysisResults");
    if (results) results.style.display = "none";

    setUploadFeedback(`Uploading ${file.name}...`);

    const formData = new FormData();
    formData.append("file", file);

    try {
        const data = await authenticatedRequest(
            `${API_BASE_URL}/api/datasets/upload`,
            { method: "POST", body: formData }
        );

        if (!data.storedFilename) {
            throw new Error("The server did not return the stored filename.");
        }

        uploadedDataset = {
            datasetId: data.datasetId,
            storedFilename: data.storedFilename,
            originalFilename: data.originalFilename || file.name
        };

        enableAnalysisButton(true);
        setUploadFeedback(
            `Upload successful: ${uploadedDataset.originalFilename}. You can now analyse it.`
        );

    } catch (error) {
        setUploadFeedback(`Upload failed: ${error.message}`);
    }
}

function displayAnalysisResults(result) {
    const panelElement = document.getElementById("analysisResults");
    const statusText = document.getElementById("analysisStatusText");
    const metrics = document.getElementById("analysisMetrics");
    const details = document.getElementById("analysisDetails");

    if (!panelElement || !statusText || !metrics || !details) return;

    const items = [
        ["Quality Score", `${Number(result.qualityScore ?? 0).toFixed(2)}%`],
        ["Total Rows", result.totalRows],
        ["Total Columns", result.totalColumns],
        ["Missing Values", result.missingValues],
        ["Invalid Values", result.invalidValues],
        ["Duplicate Records", result.duplicateRecords],
        ["Duplicate Customer IDs", result.duplicateCustomerIds],
        ["Statistical Anomalies", result.statisticalAnomalies],
        ["ML Clusters", result.numberOfClusters],
        ["Silhouette Score", Number(result.silhouetteScore ?? 0).toFixed(4)]
    ];

    statusText.textContent =
        `Analysis ${result.status} · Analysis ID: ${result.analysisId} · Dataset ID: ${result.datasetId}`;

    metrics.innerHTML = items.map(([label, value]) => `
        <div style="padding:16px;border:1px solid var(--border-color,#333);border-radius:12px">
            <p class="muted" style="font-size:13px">${escapeHtml(label)}</p>
            <h3 style="font-size:23px">${escapeHtml(value ?? "—")}</h3>
        </div>
    `).join("");

    details.innerHTML = `
        <h3>Machine Learning Summary</h3>
        <p>Segmentation successful:
            <strong>${result.segmentationSuccessful ? "Yes" : "No"}</strong></p>
        <p>Number of clusters:
            <strong>${formatNumber(result.numberOfClusters)}</strong></p>
        <p>Silhouette score:
            <strong>${Number(result.silhouetteScore ?? 0).toFixed(4)}</strong></p>
        <p>Report location:
            <strong>${escapeHtml(result.reportPath || "Not returned")}</strong></p>
        <div style="margin-top:16px">
            ${actionButton("View Reports", "go-reports")}
            ${actionButton("View Anomalies", "go-anomalies")}
        </div>
    `;

    details.querySelector('[data-action="go-reports"]')
        ?.addEventListener("click", () => navigateTo("reports"));

    details.querySelector('[data-action="go-anomalies"]')
        ?.addEventListener("click", () => navigateTo("anomalies"));

    panelElement.style.display = "block";
    panelElement.scrollIntoView({ behavior: "smooth", block: "start" });
}

async function analyseUploadedDataset() {
    if (!uploadedDataset?.storedFilename) {
        setUploadFeedback("Upload a dataset successfully before starting analysis.");
        return;
    }

    const button = document.getElementById("analyseDatasetButton");
    const statusText = document.getElementById("analysisStatusText");

    if (button) {
        button.disabled = true;
        button.textContent = "Analysing Dataset...";
    }

    if (statusText) statusText.textContent =
        "The Java analysis engine is examining your dataset...";

    try {
        const filename = encodeURIComponent(uploadedDataset.storedFilename);

        const result = await authenticatedRequest(
            `${API_BASE_URL}/api/datasets/${filename}/analyze`,
            { method: "POST" }
        );

        if (result.status !== "COMPLETED") {
            throw new Error(result.message || "Analysis did not complete.");
        }

        latestAnalysis = result;
        displayAnalysisResults(result);
        setUploadFeedback("Dataset analysis completed successfully.");

        await loadDashboardDataSilently();

        if (button) button.textContent = "Analyse Dataset Again";

    } catch (error) {
        if (statusText) statusText.textContent = `Analysis failed: ${error.message}`;
        setUploadFeedback(`Analysis failed: ${error.message}`);
        if (button) button.textContent = "Retry Analysis";
    } finally {
        if (button) button.disabled = false;
    }
}

function initializeUpload() {
    const fileInput = document.getElementById("datasetFile");
    const uploadZone = document.getElementById("uploadZone");
    const chooseButton = document.getElementById("chooseFileButton");

    if (!fileInput || !chooseButton) return;

    createAnalysisInterface();

    chooseButton.addEventListener("click", () => fileInput.click());

    document.getElementById("analyseDatasetButton")
        ?.addEventListener("click", analyseUploadedDataset);

    fileInput.addEventListener("change", () => {
        const file = fileInput.files?.[0];
        if (file) uploadDataset(file);
    });

    if (uploadZone) {
        uploadZone.addEventListener("dragover", event => {
            event.preventDefault();
            uploadZone.classList.add("drag-over");
        });

        uploadZone.addEventListener("dragleave", () => {
            uploadZone.classList.remove("drag-over");
        });

        uploadZone.addEventListener("drop", event => {
            event.preventDefault();
            uploadZone.classList.remove("drag-over");

            const file = event.dataTransfer.files[0];
            if (!file) return;

            const transfer = new DataTransfer();
            transfer.items.add(file);
            fileInput.files = transfer.files;
            fileInput.dispatchEvent(new Event("change"));
        });
    }
}

async function loadDashboardDataSilently() {
    try {
        const [dashboard, datasets] = await Promise.all([
            authenticatedRequest(`${API_BASE_URL}/api/platform/dashboard`),
            authenticatedRequest(`${API_BASE_URL}/api/management/datasets`)
        ]);

        dashboardData = dashboard;
        datasetData = datasets.datasets || [];
    } catch (error) {
        console.warn("Dashboard refresh failed:", error);
    }
}

// ------------------------------------------------------------
// DATASETS
// ------------------------------------------------------------

async function renderDatasetsPage() {
    pageContent.innerHTML = pageShell(
        "My Datasets",
        "All datasets uploaded to your account.",
        `<div id="datasetsWorkspace">${messageBox("Loading your datasets...")}</div>`
    );

    try {
        const result = await authenticatedRequest(
            `${API_BASE_URL}/api/management/datasets`
        );

        datasetData = result.datasets || [];

        const workspace = document.getElementById("datasetsWorkspace");

        if (!datasetData.length) {
            workspace.innerHTML = messageBox("You have not uploaded any datasets yet.");
            return;
        }

        workspace.innerHTML = `
            <div class="panel" style="margin-top:22px">
                <div class="panel-heading">
                    <div>
                        <h3>Your datasets (${datasetData.length})</h3>
                        <p>Dataset information retrieved from your account.</p>
                    </div>
                    ${actionButton("Upload Dataset", "go-analysis")}
                </div>
                <div class="table-wrap">
                    <table>
                        <thead>
                            <tr>
                                <th>Filename</th>
                                <th>Rows</th>
                                <th>Columns</th>
                                <th>Size</th>
                                <th>Status</th>
                                <th>Uploaded</th>
                                <th>Action</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${datasetData.map(item => `
                                <tr>
                                    <td>${escapeHtml(item.filename)}</td>
                                    <td>${formatNumber(item.rowCount)}</td>
                                    <td>${formatNumber(item.columnCount)}</td>
                                    <td>${formatNumber(
                                        (Number(item.fileSizeBytes) || 0) / 1024
                                    )} KB</td>
                                    <td>${escapeHtml(item.uploadStatus)}</td>
                                    <td>${escapeHtml(formatDate(item.uploadedAt))}</td>
                                    <td>
                                        <button class="text-button"
                                            data-dataset-id="${escapeHtml(item.datasetId)}">
                                            Details
                                        </button>
                                    </td>
                                </tr>
                            `).join("")}
                        </tbody>
                    </table>
                </div>
            </div>
            <div id="datasetDetailsPanel"></div>
        `;

        workspace.querySelector('[data-action="go-analysis"]')
            ?.addEventListener("click", () => navigateTo("analysis"));

        workspace.querySelectorAll("[data-dataset-id]").forEach(button => {
            button.addEventListener("click", () =>
                showDatasetDetails(button.dataset.datasetId)
            );
        });

    } catch (error) {
        document.getElementById("datasetsWorkspace").innerHTML =
            messageBox(error.message, "error");
    }
}

async function showDatasetDetails(datasetId) {
    const target = document.getElementById("datasetDetailsPanel");
    if (!target) return;

    target.innerHTML = messageBox("Loading dataset details...");

    try {
        const [details, history] = await Promise.all([
            authenticatedRequest(
                `${API_BASE_URL}/api/management/datasets/${datasetId}`
            ),
            authenticatedRequest(
                `${API_BASE_URL}/api/management/datasets/${datasetId}/history`
            )
        ]);

        const item = details.dataset;
        const analyses = history.history || [];

        target.innerHTML = `
            <div class="panel" style="margin-top:22px">
                <h3>Dataset details</h3>
                <p>Filename: <strong>${escapeHtml(item.filename)}</strong></p>
                <p>Dataset ID: <strong>${formatNumber(item.datasetId)}</strong></p>
                <p>Rows: <strong>${formatNumber(item.rowCount)}</strong></p>
                <p>Columns: <strong>${formatNumber(item.columnCount)}</strong></p>
                <p>Upload status: <strong>${escapeHtml(item.uploadStatus)}</strong></p>
                <p>Uploaded: <strong>${escapeHtml(formatDate(item.uploadedAt))}</strong></p>
                <h3 style="margin-top:24px">Analysis history (${analyses.length})</h3>
                ${analyses.length ? `
                    <div class="table-wrap">
                        <table>
                            <thead><tr>
                                <th>Analysis ID</th><th>Status</th>
                                <th>Quality</th><th>Missing</th>
                                <th>Duplicates</th><th>Completed</th>
                            </tr></thead>
                            <tbody>
                                ${analyses.map(a => `
                                    <tr>
                                        <td>${formatNumber(a.analysisId)}</td>
                                        <td>${escapeHtml(a.status)}</td>
                                        <td>${a.qualityScore == null ? "—" :
                                            Number(a.qualityScore).toFixed(2) + "%"}</td>
                                        <td>${formatNumber(a.missingValues)}</td>
                                        <td>${formatNumber(a.duplicateRecords)}</td>
                                        <td>${escapeHtml(formatDate(a.completedAt))}</td>
                                    </tr>
                                `).join("")}
                            </tbody>
                        </table>
                    </div>
                ` : "<p>No analysis history for this dataset yet.</p>"}
            </div>
        `;

        target.scrollIntoView({ behavior: "smooth", block: "start" });

    } catch (error) {
        target.innerHTML = messageBox(error.message, "error");
    }
}

// ------------------------------------------------------------
// DATA ANALYSIS
// ------------------------------------------------------------

function getUploadPanelMarkup() {
    const temporary = document.createElement("div");
    temporary.innerHTML = dashboardMarkup;
    return temporary.querySelector("#uploadPanel")?.outerHTML || "";
}

function renderAnalysisPage() {
    pageContent.innerHTML = pageShell(
        "Data Analysis",
        "Upload a CSV file and run the Java data analysis engine.",
        `
            <div style="margin-top:22px">
                ${getUploadPanelMarkup()}
                <div id="analysisResults" class="panel"
                    style="display:none;margin-top:22px">
                    <p class="eyebrow">ANALYSIS RESULTS</p>
                    <h3>Dataset Analysis Results</h3>
                    <p id="analysisStatusText"></p>
                    <div id="analysisMetrics"
                        style="display:grid;grid-template-columns:repeat(auto-fit,minmax(145px,1fr));gap:14px">
                    </div>
                    <div id="analysisDetails" style="margin-top:20px"></div>
                </div>
            </div>
        `
    );

    initializeUpload();
}

// ------------------------------------------------------------
// ANOMALY DETECTION
// ------------------------------------------------------------

async function renderAnomaliesPage() {
    pageContent.innerHTML = pageShell(
        "Anomaly Detection",
        "Review anomaly records saved by the analysis engine.",
        `<div id="anomaliesWorkspace">${messageBox("Loading anomaly records...")}</div>`
    );

    try {
        const dashboard = await authenticatedRequest(
            `${API_BASE_URL}/api/platform/dashboard`
        );

        const analyses = dashboard.recentAnalyses || [];
        const target = document.getElementById("anomaliesWorkspace");

        if (!analyses.length) {
            target.innerHTML = messageBox("No completed analyses are available yet.");
            return;
        }

        target.innerHTML = `
            ${panel("Select an analysis", "Choose an analysis to inspect its saved anomalies.", `
                <select id="anomalyAnalysisSelect"
                    style="padding:12px;width:100%;max-width:450px">
                    ${analyses.map(a => `
                        <option value="${escapeHtml(a.analysis_id)}">
                            Analysis #${escapeHtml(a.analysis_id)} ·
                            ${escapeHtml(a.analysis_status)}
                        </option>
                    `).join("")}
                </select>
                <button class="primary-button" id="loadAnomaliesButton"
                    style="margin-top:14px">Load Anomalies</button>
            `)}
            <div id="anomalyResults" style="margin-top:20px"></div>
        `;

        document.getElementById("loadAnomaliesButton")
            .addEventListener("click", loadSelectedAnomalies);

        await loadSelectedAnomalies();

    } catch (error) {
        document.getElementById("anomaliesWorkspace").innerHTML =
            messageBox(error.message, "error");
    }
}

async function loadSelectedAnomalies() {
    const select = document.getElementById("anomalyAnalysisSelect");
    const target = document.getElementById("anomalyResults");
    if (!select || !target) return;

    target.innerHTML = messageBox("Loading anomalies...");

    try {
        const result = await authenticatedRequest(
            `${API_BASE_URL}/api/platform/analyses/${select.value}/anomalies`
        );

        const anomalies = result.anomalies || [];

        if (!anomalies.length) {
            target.innerHTML = messageBox(
                "No anomaly records were saved for this analysis."
            );
            return;
        }

        target.innerHTML = panel(
            `Anomalies (${anomalies.length})`,
            `Saved anomaly records for analysis #${select.value}.`,
            `
                <div class="table-wrap">
                    <table>
                        <thead><tr>
                            <th>Row</th><th>Column</th><th>Value</th>
                            <th>Type</th><th>Severity</th><th>Description</th>
                        </tr></thead>
                        <tbody>
                            ${anomalies.map(a => `
                                <tr>
                                    <td>${formatNumber(a.source_row_number)}</td>
                                    <td>${escapeHtml(a.column_name)}</td>
                                    <td>${escapeHtml(a.detected_value)}</td>
                                    <td>${escapeHtml(a.anomaly_type)}</td>
                                    <td>${escapeHtml(a.severity)}</td>
                                    <td>${escapeHtml(a.description)}</td>
                                </tr>
                            `).join("")}
                        </tbody>
                    </table>
                </div>
            `
        );
    } catch (error) {
        target.innerHTML = messageBox(error.message, "error");
    }
}

// ------------------------------------------------------------
// MACHINE LEARNING
// ------------------------------------------------------------

async function renderMachineLearningPage() {
    pageContent.innerHTML = pageShell(
        "Machine Learning",
        "Explore existing clustering results or run an additional model.",
        `<div id="mlWorkspace">${messageBox("Loading datasets and analysis history...")}</div>`
    );

    try {
        const [datasetsResponse, dashboard] = await Promise.all([
            authenticatedRequest(`${API_BASE_URL}/api/management/datasets`),
            authenticatedRequest(`${API_BASE_URL}/api/platform/dashboard`)
        ]);

        const datasets = datasetsResponse.datasets || [];
        const analyses = dashboard.recentAnalyses || [];

        const historyMarkup = analyses.length ? analyses.map(a => `
            <tr>
                <td>${formatNumber(a.analysis_id)}</td>
                <td>${formatNumber(a.dataset_id)}</td>
                <td>${escapeHtml(a.analysis_status)}</td>
                <td>${a.quality_score == null ? "—" :
                    Number(a.quality_score).toFixed(2) + "%"}</td>
                <td>${formatNumber(a.statistical_anomalies)}</td>
            </tr>
        `).join("") : `<tr><td colspan="5">No analysis results available.</td></tr>`;

        document.getElementById("mlWorkspace").innerHTML = `
            ${panel("Existing analysis results",
                "These are saved analysis results from your account.", `
                    <div class="table-wrap">
                        <table>
                            <thead><tr>
                                <th>Analysis</th><th>Dataset</th>
                                <th>Status</th><th>Quality</th><th>Anomalies</th>
                            </tr></thead>
                            <tbody>${historyMarkup}</tbody>
                        </table>
                    </div>
                `)}
            ${panel("Run a machine learning model",
                "Supply numeric values from your dataset. Use comma-separated numbers.", `
                    <label for="mlDataset">Dataset</label>
                    <select id="mlDataset"
                        style="display:block;width:100%;max-width:450px;padding:12px;margin:8px 0 16px">
                        ${datasets.map(d => `
                            <option value="${escapeHtml(d.datasetId)}">
                                ${escapeHtml(d.filename)}
                            </option>
                        `).join("")}
                    </select>

                    <label for="mlModel">Algorithm</label>
                    <select id="mlModel"
                        style="display:block;width:100%;max-width:450px;padding:12px;margin:8px 0 16px">
                        <option value="DBSCAN">DBSCAN</option>
                        <option value="HIERARCHICAL">Hierarchical Clustering</option>
                        <option value="KMEANS">K-Means</option>
                        <option value="ISOLATION_FOREST">Isolation Forest</option>
                    </select>

                    <label for="mlValues">Numeric values</label>
                    <textarea id="mlValues" rows="5"
                        placeholder="Example: 12, 15, 18, 20, 95"
                        style="display:block;width:100%;margin:8px 0 16px;padding:12px"></textarea>

                    <p class="muted">Enter between 2 and 10,000 finite numeric values.
                    These values must come from the dataset you selected.</p>

                    <button class="primary-button" id="runMlButton">
                        Run Model
                    </button>
                    <div id="mlRunResult" style="margin-top:18px"></div>
                `)}
        `;

        document.getElementById("runMlButton")
            .addEventListener("click", runSelectedMlModel);

    } catch (error) {
        document.getElementById("mlWorkspace").innerHTML =
            messageBox(error.message, "error");
    }
}

async function runSelectedMlModel() {
    const datasetId = document.getElementById("mlDataset")?.value;
    const model = document.getElementById("mlModel")?.value;
    const raw = document.getElementById("mlValues")?.value || "";
    const target = document.getElementById("mlRunResult");

    const values = raw.split(/[,;\s]+/)
        .map(value => value.trim())
        .filter(Boolean)
        .map(Number);

    if (!datasetId) {
        target.innerHTML = messageBox("Upload a dataset before running a model.", "error");
        return;
    }

    if (values.length < 2 || values.length > 10000 ||
        values.some(value => !Number.isFinite(value))) {
        target.innerHTML = messageBox(
            "Enter between 2 and 10,000 valid numeric values.", "error"
        );
        return;
    }

    target.innerHTML = messageBox("Running model...");

    try {
        const result = await authenticatedRequest(
            `${API_BASE_URL}/api/platform/ml/run`,
            {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    datasetId: Number(datasetId),
                    model,
                    values
                })
            }
        );

        target.innerHTML = panel("Model execution completed",
            "Results returned by the backend.", `
                <p>Model: <strong>${escapeHtml(result.model)}</strong></p>
                <p>Records processed: <strong>${formatNumber(result.records)}</strong></p>
                <p>Clusters: <strong>${formatNumber(result.clusters)}</strong></p>
                <p>Noise points: <strong>${formatNumber(result.noisePoints)}</strong></p>
                <p>Anomalies: <strong>${formatNumber(result.anomalies)}</strong></p>
                <p>Model run ID: <strong>${formatNumber(result.modelRunId)}</strong></p>
                <pre style="white-space:pre-wrap;overflow-wrap:anywhere;margin-top:14px">${escapeHtml(JSON.stringify(result, null, 2))}</pre>
            `);
    } catch (error) {
        target.innerHTML = messageBox(error.message, "error");
    }
}

// ------------------------------------------------------------
// REPORTS
// ------------------------------------------------------------

async function renderReportsPage() {
    pageContent.innerHTML = pageShell(
        "Reports",
        "Download CSV, HTML or PDF reports for your completed analyses.",
        `<div id="reportsWorkspace">${messageBox("Loading available reports...")}</div>`
    );

    try {
        const dashboard = await authenticatedRequest(
            `${API_BASE_URL}/api/platform/dashboard`
        );

        const analyses = dashboard.recentAnalyses || [];

        if (!analyses.length) {
            document.getElementById("reportsWorkspace").innerHTML =
                messageBox("No analysis reports are available yet.");
            return;
        }

        document.getElementById("reportsWorkspace").innerHTML = `
            <div class="panel" style="margin-top:22px">
                <div class="panel-heading">
                    <div>
                        <h3>Available reports</h3>
                        <p>Choose a format to download an analysis report.</p>
                    </div>
                </div>
                <div class="table-wrap">
                    <table>
                        <thead><tr>
                            <th>Analysis ID</th><th>Dataset ID</th>
                            <th>Status</th><th>Quality</th><th>Report format</th>
                        </tr></thead>
                        <tbody>
                            ${analyses.map(a => `
                                <tr>
                                    <td>${formatNumber(a.analysis_id)}</td>
                                    <td>${formatNumber(a.dataset_id)}</td>
                                    <td>${escapeHtml(a.analysis_status)}</td>
                                    <td>${a.quality_score == null ? "—" :
                                        Number(a.quality_score).toFixed(2) + "%"}</td>
                                    <td>
                                        <select data-report-format="${escapeHtml(a.analysis_id)}"
                                            style="padding:8px">
                                            <option value="csv">CSV</option>
                                            <option value="html">HTML</option>
                                            <option value="pdf">PDF</option>
                                        </select>
                                        <button class="text-button"
                                            data-download-report="${escapeHtml(a.analysis_id)}">
                                            Download
                                        </button>
                                    </td>
                                </tr>
                            `).join("")}
                        </tbody>
                    </table>
                </div>
            </div>
        `;

        document.querySelectorAll("[data-download-report]").forEach(button => {
            button.addEventListener("click", () =>
                downloadReport(button.dataset.downloadReport)
            );
        });

    } catch (error) {
        document.getElementById("reportsWorkspace").innerHTML =
            messageBox(error.message, "error");
    }
}

async function downloadReport(analysisId) {
    const select = document.querySelector(
        `[data-report-format="${CSS.escape(String(analysisId))}"]`
    );

    const format = select?.value || "csv";

    try {
        const response = await fetch(
            `${API_BASE_URL}/api/platform/reports/${analysisId}?format=${format}`,
            {
                headers: {
                    Authorization: `Bearer ${getAuthToken()}`
                }
            }
        );

        if (!response.ok) {
            let error = {};
            try { error = await response.json(); } catch {}
            throw new Error(error.error || `Report download failed (${response.status}).`);
        }

        const blob = await response.blob();
        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");

        link.href = url;
        link.download = `datasentry-analysis-${analysisId}.${format}`;
        document.body.appendChild(link);
        link.click();
        link.remove();

        URL.revokeObjectURL(url);

    } catch (error) {
        alert(error.message);
    }
}

// ------------------------------------------------------------
// ASSISTANT
// ------------------------------------------------------------

async function renderAssistantPage() {
    pageContent.innerHTML = pageShell(
        "Data Assistant",
        "Ask questions about your latest saved data analysis.",
        `
            ${messageBox(
                "This version uses a local rule-based assistant. It answers questions using your latest analysis; it is not a generative AI model."
            )}
            <div class="panel" style="margin-top:22px">
                <div class="panel-heading">
                    <div>
                        <h3>Conversation</h3>
                        <p>Ask about quality, missing values, duplicates or anomalies.</p>
                    </div>
                </div>
                <div id="chatMessages"
                    style="min-height:180px;max-height:420px;overflow-y:auto;padding:12px">
                    <p class="muted">Start a conversation by asking a question.</p>
                </div>
                <form id="chatForm" style="display:flex;gap:10px;flex-wrap:wrap;margin-top:16px">
                    <input id="chatMessage" type="text" maxlength="4000"
                        placeholder="Ask about your latest analysis..."
                        required style="flex:1;min-width:200px;padding:13px">
                    <button class="primary-button" type="submit">Send</button>
                </form>
            </div>
            <div id="conversationList" style="margin-top:20px"></div>
        `
    );

    document.getElementById("chatForm")
        .addEventListener("submit", sendChatMessage);

    loadConversations();
}

function appendChatMessage(sender, content) {
    const target = document.getElementById("chatMessages");
    if (!target) return;

    const empty = target.querySelector(".muted");
    if (empty) target.innerHTML = "";

    const item = document.createElement("div");
    item.style.cssText =
        "padding:12px;margin:10px 0;border-radius:10px;background:var(--surface-secondary,rgba(128,128,128,.08))";

    const heading = document.createElement("strong");
    heading.textContent = sender;

    const body = document.createElement("p");
    body.style.whiteSpace = "pre-wrap";
    body.textContent = content;

    item.append(heading, body);
    target.appendChild(item);
    target.scrollTop = target.scrollHeight;
}

async function sendChatMessage(event) {
    event.preventDefault();

    const input = document.getElementById("chatMessage");
    const message = input.value.trim();
    if (!message) return;

    appendChatMessage("You", message);
    input.value = "";

    try {
        const body = { message };

        if (activeConversationId) {
            body.conversationId = activeConversationId;
        }

        const result = await authenticatedRequest(
            `${API_BASE_URL}/api/platform/chat`,
            {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(body)
            }
        );

        activeConversationId = result.conversationId;
        appendChatMessage("Data Assistant", result.answer);
        loadConversations();

    } catch (error) {
        appendChatMessage("System", error.message);
    }
}

async function loadConversations() {
    const target = document.getElementById("conversationList");
    if (!target) return;

    try {
        const conversations = await authenticatedRequest(
            `${API_BASE_URL}/api/platform/chat/conversations`
        );

        target.innerHTML = panel("Saved conversations",
            "Your previous conversations stored by the backend.", `
                ${conversations.length ? conversations.map(c => `
                    <div style="padding:10px;border-bottom:1px solid var(--border-color,#444)">
                        <strong>${escapeHtml(c.title)}</strong>
                        <p class="muted">${escapeHtml(formatDate(c.updated_at))}</p>
                        <button class="text-button"
                            data-conversation="${escapeHtml(c.conversation_id)}">
                            Continue
                        </button>
                    </div>
                `).join("") : "<p>No saved conversations yet.</p>"}
            `
        );

        target.querySelectorAll("[data-conversation]").forEach(button => {
            button.addEventListener("click", () => {
                activeConversationId = Number(button.dataset.conversation);
                appendChatMessage("System",
                    `Continuing conversation #${activeConversationId}.`);
            });
        });

    } catch (error) {
        target.innerHTML = messageBox(error.message, "error");
    }
}

// ------------------------------------------------------------
// AUDIT LOGS
// ------------------------------------------------------------

async function renderAuditPage() {
    pageContent.innerHTML = pageShell(
        "Audit Logs",
        "Recent activity recorded for your account.",
        `<div id="auditWorkspace">${messageBox("Loading audit records...")}</div>`
    );

    try {
        const records = await authenticatedRequest(
            `${API_BASE_URL}/api/platform/audit`
        );

        document.getElementById("auditWorkspace").innerHTML = `
            <div class="panel" style="margin-top:22px">
                <div class="panel-heading">
                    <div>
                        <h3>Account activity (${records.length})</h3>
                        <p>Most recent audit events returned by the backend.</p>
                    </div>
                </div>
                ${records.length ? `
                    <div class="table-wrap">
                        <table>
                            <thead><tr>
                                <th>Action</th><th>Entity</th>
                                <th>Entity ID</th><th>Details</th><th>Date</th>
                            </tr></thead>
                            <tbody>
                                ${records.map(r => `
                                    <tr>
                                        <td>${escapeHtml(r.action)}</td>
                                        <td>${escapeHtml(r.entity_type)}</td>
                                        <td>${escapeHtml(r.entity_id)}</td>
                                        <td>${escapeHtml(r.details)}</td>
                                        <td>${escapeHtml(formatDate(r.created_at))}</td>
                                    </tr>
                                `).join("")}
                            </tbody>
                        </table>
                    </div>
                ` : "<p>No audit events have been recorded yet.</p>"}
            </div>
        `;
    } catch (error) {
        document.getElementById("auditWorkspace").innerHTML =
            messageBox(error.message, "error");
    }
}

// ------------------------------------------------------------
// SUBSCRIPTIONS
// ------------------------------------------------------------

async function renderSubscriptionsPage() {
    pageContent.innerHTML = pageShell(
        "Subscriptions",
        "Review the subscription plans available to your account.",
        `<div id="subscriptionsWorkspace">${messageBox("Loading subscription plans...")}</div>`
    );

    try {
        const plans = await authenticatedRequest(
            `${API_BASE_URL}/api/platform/subscriptions/plans`
        );

        const target = document.getElementById("subscriptionsWorkspace");

        target.innerHTML = `
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:18px;margin-top:22px">
                ${plans.map(plan => `
                    <article class="panel">
                        <p class="eyebrow">${escapeHtml(plan.plan_code)}</p>
                        <h3>${escapeHtml(plan.plan_name)}</h3>
                        <p class="muted">${escapeHtml(plan.description || "")}</p>
                        <h2 style="margin:20px 0">
                            ${escapeHtml(plan.currency || "")}
                            ${formatNumber(plan.price)}
                            <small style="font-size:13px">/${escapeHtml(plan.billing_interval || "once")}</small>
                        </h2>
                        <button class="primary-button"
                            data-plan-code="${escapeHtml(plan.plan_code)}"
                            data-plan-price="${escapeHtml(plan.price)}">
                            ${Number(plan.price) > 0 ? "Choose Plan" : "Free Plan"}
                        </button>
                    </article>
                `).join("")}
            </div>
            <div id="checkoutFeedback" style="margin-top:18px"></div>
            ${messageBox(
                "Paid subscriptions require Stripe credentials and a configured webhook before payments can be accepted."
            )}
        `;

        target.querySelectorAll("[data-plan-code]").forEach(button => {
            button.addEventListener("click", () => {
                chooseSubscriptionPlan(
                    button.dataset.planCode,
                    Number(button.dataset.planPrice)
                );
            });
        });

    } catch (error) {
        document.getElementById("subscriptionsWorkspace").innerHTML =
            messageBox(error.message, "error");
    }
}

async function chooseSubscriptionPlan(planCode, price) {
    const target = document.getElementById("checkoutFeedback");
    if (!target) return;

    if (price <= 0) {
        target.innerHTML = messageBox(
            "The free plan does not require payment. Your account can continue using the available features."
        );
        return;
    }

    const origin = window.location.origin;
    const path = window.location.pathname;

    target.innerHTML = messageBox("Requesting Stripe checkout...");

    try {
        const result = await authenticatedRequest(
            `${API_BASE_URL}/api/platform/subscriptions/checkout`,
            {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    planCode,
                    successUrl: `${origin}${path}?payment=success`,
                    cancelUrl: `${origin}${path}?payment=cancelled`
                })
            }
        );

        if (!result.checkoutUrl) {
            throw new Error("The server did not return a checkout URL.");
        }

        target.innerHTML = messageBox("Checkout session created. Redirecting...");
        window.location.href = result.checkoutUrl;

    } catch (error) {
        target.innerHTML = messageBox(error.message, "error");
    }
}

// ------------------------------------------------------------
// INITIALIZATION
// ------------------------------------------------------------

initializeUpload();
initializeDashboardButtons();
checkApiHealth();

if (getAuthToken()) {
    loadDashboard();
}

setInterval(checkApiHealth, 30000);