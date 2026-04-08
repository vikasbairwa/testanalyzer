package io.github.vikasbairwa.testanalyzer.api;

import io.github.vikasbairwa.testanalyzer.entity.TestRun;
import io.github.vikasbairwa.testanalyzer.service.GateCheckService;
import io.github.vikasbairwa.testanalyzer.service.MasterCoverageService;
import io.github.vikasbairwa.testanalyzer.service.ReportProcessingService;
import io.github.vikasbairwa.testanalyzer.service.TestReportService;
import io.github.vikasbairwa.testanalyzer.service.TrendAnalysisService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
public class TestReportController {

    private final ReportProcessingService reportProcessingService;
    private final TestReportService testReportService;
    private final TrendAnalysisService trendAnalysisService;
    private final MasterCoverageService masterCoverageService;
    private final GateCheckService gateCheckService;

    public TestReportController(
            ReportProcessingService reportProcessingService,
            TestReportService testReportService,
            TrendAnalysisService trendAnalysisService,
            MasterCoverageService masterCoverageService,
            GateCheckService gateCheckService
    ) {
        this.reportProcessingService = reportProcessingService;
        this.testReportService = testReportService;
        this.trendAnalysisService = trendAnalysisService;
        this.masterCoverageService = masterCoverageService;
        this.gateCheckService = gateCheckService;
    }

    @PostMapping(path = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportUploadResponse> upload(@RequestPart("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        try {
            TestRun savedRun = reportProcessingService.processAndPersist(file);
            return ResponseEntity.status(HttpStatus.CREATED).body(toUploadResponse(savedRun));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping("/latest")
    public ResponseEntity<LatestReportResponse> latest() {
        return testReportService.latestRun()
                .map(run -> ResponseEntity.ok(toLatestResponse(run)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/trends")
    public ResponseEntity<TrendAveragesResponse> trends() {
        List<Double> movingAverages = trendAnalysisService.movingAverageLineCoverage();
        return ResponseEntity.ok(new TrendAveragesResponse(movingAverages));
    }

    @GetMapping("/flaky")
    public ResponseEntity<List<FlakyTestResponse>> flaky() {
        return ResponseEntity.ok(trendAnalysisService.flakyTests());
    }

    @GetMapping("/master-coverage")
    public ResponseEntity<MasterCoverageResponse> masterCoverage() {
        double percentage = masterCoverageService.masterLineCoverage().orElse(0.0);
        return ResponseEntity.ok(new MasterCoverageResponse(percentage));
    }

    @GetMapping("/check-gate")
    public ResponseEntity<GateCheckResponse> checkGate(
            @RequestParam("runId") long runId,
            @RequestParam(value = "minPss", required = false) Double minPss,
            @RequestParam(value = "minCoverage", required = false) Double minCoverage
    ) {
        try {
            return ResponseEntity.ok(gateCheckService.evaluate(runId, minPss, minCoverage));
        } catch (IllegalArgumentException notFound) {
            return ResponseEntity.notFound().build();
        }
    }

    private ReportUploadResponse toUploadResponse(TestRun run) {
        return new ReportUploadResponse(
                run.getId(),
                run.getReportName(),
                run.getTotalTests(),
                run.getTotalFailures(),
                run.getTotalErrors(),
                run.getTotalSkipped(),
                run.getCoverageMetrics().size(),
                lineCoveragePercentage(run),
                run.getUploadedAt()
        );
    }

    private LatestReportResponse toLatestResponse(TestRun run) {
        return new LatestReportResponse(
                run.getId(),
                run.getReportName(),
                run.getTotalTests(),
                run.getTotalFailures(),
                run.getTotalErrors(),
                run.getTotalSkipped(),
                run.getCoverageMetrics().size(),
                lineCoveragePercentage(run),
                run.getUploadedAt()
        );
    }

    private double lineCoveragePercentage(TestRun run) {
        return run.getCoverageMetrics().stream()
                .filter(metric -> "LINE".equals(metric.getCounterType()))
                .findFirst()
                .map(metric -> {
                    int total = metric.getMissed() + metric.getCovered();
                    return total == 0 ? 0.0 : (metric.getCovered() * 100.0) / total;
                })
                .orElse(0.0);
    }
}
