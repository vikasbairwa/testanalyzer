package io.github.vikasbairwa.testanalyzer.service;

import io.github.vikasbairwa.testanalyzer.api.GateCheckResponse;
import io.github.vikasbairwa.testanalyzer.entity.TestRun;
import io.github.vikasbairwa.testanalyzer.repository.TestRunRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class GateCheckService {

    private static final Logger log = LoggerFactory.getLogger(GateCheckService.class);

    private final TestRunRepository testRunRepository;
    private final TrendAnalysisService trendAnalysisService;
    private final MasterCoverageService masterCoverageService;
    private final double defaultMinPss;
    private final double defaultMinCoverage;

    public GateCheckService(
            TestRunRepository testRunRepository,
            TrendAnalysisService trendAnalysisService,
            MasterCoverageService masterCoverageService,
            @Value("${testviz.gate.default-min-pss:0.8}") double defaultMinPss,
            @Value("${testviz.gate.default-min-coverage:80.0}") double defaultMinCoverage
    ) {
        this.testRunRepository = testRunRepository;
        this.trendAnalysisService = trendAnalysisService;
        this.masterCoverageService = masterCoverageService;
        this.defaultMinPss = defaultMinPss;
        this.defaultMinCoverage = defaultMinCoverage;
    }

    @Transactional(readOnly = true)
    public GateCheckResponse evaluate(long runId, Double minPssOverride, Double minCoverageOverride) {
        GateResult gateResult = evaluateResult(runId, minPssOverride, minCoverageOverride);
        return switch (gateResult) {
            case GatePassed passed -> new GateCheckResponse(
                    true,
                    List.of(),
                    passed.runId(),
                    passed.pss(),
                    passed.coverage(),
                    passed.minPss(),
                    passed.minCoverage()
            );
            case GateFailed failed -> new GateCheckResponse(
                    false,
                    failed.reasons(),
                    failed.runId(),
                    failed.pss(),
                    failed.coverage(),
                    failed.minPss(),
                    failed.minCoverage()
            );
        };
    }

    @Transactional(readOnly = true)
    public GateResult evaluateResult(long runId, Double minPssOverride, Double minCoverageOverride) {
        TestRun run = testRunRepository.findById(runId)
                .orElseThrow(() -> new IllegalArgumentException("Run not found: " + runId));

        double minPss = minPssOverride != null ? minPssOverride : defaultMinPss;
        double minCoverage = minCoverageOverride != null ? minCoverageOverride : defaultMinCoverage;
        double pss = trendAnalysisService.projectPss();
        double coverage = masterCoverageService.masterLineCoverage()
                .orElseGet(() -> runLineCoverage(run));

        List<String> reasons = new ArrayList<>();
        if (pss < minPss) {
            reasons.add("PSS %.2f is below threshold %.2f".formatted(pss, minPss));
        }
        if (coverage < minCoverage) {
            reasons.add("Coverage %.2f%% is below threshold %.2f%%".formatted(coverage, minCoverage));
        }

        if (reasons.isEmpty()) {
            log.info("Gate check passed for runId={} (pss={}, coverage={})", runId, pss, coverage);
            return new GatePassed(runId, pss, coverage, minPss, minCoverage);
        }

        log.info("Gate check failed for runId={} reasons={}", runId, reasons);
        return new GateFailed(runId, pss, coverage, minPss, minCoverage, List.copyOf(reasons));
    }

    private double runLineCoverage(TestRun run) {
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
