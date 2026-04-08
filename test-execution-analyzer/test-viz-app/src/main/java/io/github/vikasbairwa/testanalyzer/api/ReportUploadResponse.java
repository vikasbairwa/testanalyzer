package io.github.vikasbairwa.testanalyzer.api;

import java.time.LocalDateTime;

public record ReportUploadResponse(
        Long runId,
        String reportName,
        int totalTests,
        int totalFailures,
        int totalErrors,
        int totalSkipped,
        int coverageCounterCount,
        double lineCoveragePercentage,
        LocalDateTime uploadedAt
) {}
