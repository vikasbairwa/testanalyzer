package io.github.vikasbairwa.testanalyzer.service;

import io.github.vikasbairwa.testanalyzer.entity.CoverageMetric;
import io.github.vikasbairwa.testanalyzer.entity.TestCaseResult;
import io.github.vikasbairwa.testanalyzer.entity.TestRun;
import io.github.vikasbairwa.testanalyzer.entity.TestStatus;
import io.github.vikasbairwa.testanalyzer.repository.TestRunRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TrendAnalysisServiceTest {

    private final TestRunRepository testRunRepository = mock(TestRunRepository.class);
    private final TrendAnalysisService trendAnalysisService = new TrendAnalysisService(testRunRepository);

    @Test
    void movingAverageLineCoverage_withFewerThanTenRuns_returnsSingleWindowAverage() {
        TestRun run1 = runWithCoverage("run-1", 80);
        TestRun run2 = runWithCoverage("run-2", 90);
        TestRun run3 = runWithCoverage("run-3", 100);

        // Repository returns latest first (DESC).
        when(testRunRepository.findTop20ByOrderByUploadedAtDesc())
                .thenReturn(List.of(run3, run2, run1));

        List<Double> averages = trendAnalysisService.movingAverageLineCoverage();

        assertThat(averages).hasSize(1);
        assertThat(averages.getFirst()).isEqualTo(90.0);
    }

    @Test
    void movingAverageLineCoverage_withElevenRuns_returnsSlidingAverages() {
        List<TestRun> latestDesc = List.of(
                runWithCoverage("r11", 100),
                runWithCoverage("r10", 90),
                runWithCoverage("r9", 80),
                runWithCoverage("r8", 70),
                runWithCoverage("r7", 60),
                runWithCoverage("r6", 50),
                runWithCoverage("r5", 40),
                runWithCoverage("r4", 30),
                runWithCoverage("r3", 20),
                runWithCoverage("r2", 10),
                runWithCoverage("r1", 0)
        );
        when(testRunRepository.findTop20ByOrderByUploadedAtDesc()).thenReturn(latestDesc);

        List<Double> averages = trendAnalysisService.movingAverageLineCoverage();

        assertThat(averages).hasSize(2);
        assertThat(averages.get(0)).isEqualTo(45.0);
        assertThat(averages.get(1)).isEqualTo(55.0);
    }

    @Test
    void flakyTests_detectsStatusChangesAtLeastTwiceInLastFiveRuns() {
        TestRun run1 = new TestRun("r1", 2, 0, 0, 0, 1.0);
        run1.addTestCaseResult(new TestCaseResult("criticalPath", "CheckoutTest", 0.1, TestStatus.PASSED, null, null));

        TestRun run2 = new TestRun("r2", 2, 1, 0, 0, 1.0);
        run2.addTestCaseResult(new TestCaseResult("criticalPath", "CheckoutTest", 0.1, TestStatus.FAILED, "boom", "AssertionError"));

        TestRun run3 = new TestRun("r3", 2, 0, 0, 0, 1.0);
        run3.addTestCaseResult(new TestCaseResult("criticalPath", "CheckoutTest", 0.1, TestStatus.PASSED, null, null));

        TestRun run4 = new TestRun("r4", 2, 0, 0, 0, 1.0);
        run4.addTestCaseResult(new TestCaseResult("criticalPath", "CheckoutTest", 0.1, TestStatus.PASSED, null, null));

        TestRun run5 = new TestRun("r5", 2, 0, 0, 0, 1.0);
        run5.addTestCaseResult(new TestCaseResult("criticalPath", "CheckoutTest", 0.1, TestStatus.PASSED, null, null));

        // Latest first (DESC): r5 -> r1
        when(testRunRepository.findTop5ByOrderByUploadedAtDesc())
                .thenReturn(List.of(run5, run4, run3, run2, run1));

        var flakyTests = trendAnalysisService.flakyTests();

        assertThat(flakyTests).hasSize(1);
        assertThat(flakyTests.getFirst().testName()).isEqualTo("CheckoutTest.criticalPath");
        assertThat(flakyTests.getFirst().statusFlipCount()).isEqualTo(2);
    }

    private TestRun runWithCoverage(String name, int coveredPercent) {
        int covered = coveredPercent;
        int missed = 100 - coveredPercent;
        TestRun run = new TestRun(name, 0, 0, 0, 0, 0.0);
        run.addCoverageMetric(new CoverageMetric("LINE", missed, covered));
        return run;
    }
}
