package io.github.vikasbairwa.testanalyzer.service;

import io.github.vikasbairwa.testanalyzer.api.FlakyTestResponse;
import io.github.vikasbairwa.testanalyzer.entity.TestCaseResult;
import io.github.vikasbairwa.testanalyzer.entity.TestRun;
import io.github.vikasbairwa.testanalyzer.entity.TestStatus;
import io.github.vikasbairwa.testanalyzer.repository.TestRunRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Gatherers;

@Service
public class TrendAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(TrendAnalysisService.class);

    private final TestRunRepository testRunRepository;

    public TrendAnalysisService(TestRunRepository testRunRepository) {
        this.testRunRepository = testRunRepository;
    }

    @Transactional(readOnly = true)
    public List<Double> movingAverageLineCoverage() {
        List<TestRun> latestRunsDesc = testRunRepository.findTop20ByOrderByUploadedAtDesc();
        if (latestRunsDesc.isEmpty()) {
            log.debug("No runs found for moving average calculation");
            return List.of();
        }

        List<TestRun> runsInChronologicalOrder = latestRunsDesc.reversed();
        List<Double> perRunLineCoverage = runsInChronologicalOrder.stream()
                .map(this::lineCoveragePercentage)
                .toList();

        int windowSize = Math.min(10, perRunLineCoverage.size());
        if (windowSize == 0) {
            return List.of();
        }

        List<Double> averages = perRunLineCoverage.stream()
                .gather(Gatherers.windowSliding(windowSize))
                .map(window -> window.stream().mapToDouble(Double::doubleValue).average().orElse(0.0))
                .toList();
        log.info(
                "Computed {} moving-average points using {} runs and windowSize={}",
                averages.size(),
                perRunLineCoverage.size(),
                windowSize
        );
        return averages;
    }

    @Transactional(readOnly = true)
    public List<FlakyTestResponse> flakyTests() {
        List<TestRun> latestRunsDesc = testRunRepository.findTop5ByOrderByUploadedAtDesc();
        if (latestRunsDesc.isEmpty()) {
            log.debug("No runs found for flaky test analysis");
            return List.of();
        }

        List<TestRun> runsInChronologicalOrder = latestRunsDesc.reversed();
        Map<String, List<BinaryStatus>> statusHistoryByTest = statusHistoryByTest(runsInChronologicalOrder);

        List<FlakyTestResponse> flakyTests = statusHistoryByTest.entrySet().stream()
                .map(entry -> {
                    int flips = statusFlipCount(entry.getValue());
                    double pss = pss(entry.getValue(), flips);
                    return new FlakyTestResponse(
                            entry.getKey(),
                            flips,
                            stabilityScore(pss),
                            pss
                    );
                })
                .filter(flaky -> flaky.statusFlipCount() >= 2)
                .sorted(Comparator
                        .comparingInt(FlakyTestResponse::statusFlipCount).reversed()
                        .thenComparing(FlakyTestResponse::testName))
                .toList();
        log.info("Computed flaky test list with {} candidates", flakyTests.size());
        return flakyTests;
    }

    @Transactional(readOnly = true)
    public double projectPss() {
        List<TestRun> latestRunsDesc = testRunRepository.findTop5ByOrderByUploadedAtDesc();
        if (latestRunsDesc.isEmpty()) {
            log.debug("No runs available for project PSS; defaulting to 1.0");
            return 1.0;
        }
        Map<String, List<BinaryStatus>> statusHistoryByTest = statusHistoryByTest(latestRunsDesc.reversed());
        if (statusHistoryByTest.isEmpty()) {
            log.debug("No normalized test status history available; defaulting project PSS to 1.0");
            return 1.0;
        }
        double pss = statusHistoryByTest.values().stream()
                .mapToDouble(statuses -> pss(statuses, statusFlipCount(statuses)))
                .min()
                .orElse(1.0);
        log.info("Computed project PSS={}", pss);
        return pss;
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

    private Optional<BinaryStatus> normalizeStatus(TestStatus status) {
        return switch (status) {
            case PASSED -> Optional.of(BinaryStatus.PASS);
            case FAILED, ERROR -> Optional.of(BinaryStatus.FAIL);
            case SKIPPED -> Optional.empty();
        };
    }

    private Map<String, List<BinaryStatus>> statusHistoryByTest(List<TestRun> runsInChronologicalOrder) {
        Map<String, List<BinaryStatus>> statusHistoryByTest = new LinkedHashMap<>();
        for (TestRun run : runsInChronologicalOrder) {
            for (TestCaseResult testCase : run.getTestCaseResults()) {
                Optional<BinaryStatus> normalized = normalizeStatus(testCase.getStatus());
                if (normalized.isEmpty()) {
                    continue;
                }
                String key = testCase.getClassName() + "." + testCase.getName();
                statusHistoryByTest.computeIfAbsent(key, ignored -> new ArrayList<>()).add(normalized.get());
            }
        }
        return statusHistoryByTest;
    }

    private int statusFlipCount(List<BinaryStatus> statuses) {
        if (statuses.size() < 2) {
            return 0;
        }
        int flips = 0;
        for (int i = 1; i < statuses.size(); i++) {
            if (statuses.get(i) != statuses.get(i - 1)) {
                flips++;
            }
        }
        return flips;
    }

    private double pss(List<BinaryStatus> statuses, int flips) {
        if (statuses.size() < 2) {
            return 1.0;
        }
        double maxTransitions = statuses.size() - 1.0;
        return Math.max(0.0, 1.0 - (flips / maxTransitions));
    }

    private String stabilityScore(double pss) {
        if (pss < 0.6) {
            return "Low";
        }
        if (pss < 0.85) {
            return "Medium";
        }
        return "Stable";
    }

    private enum BinaryStatus {
        PASS, FAIL
    }
}
