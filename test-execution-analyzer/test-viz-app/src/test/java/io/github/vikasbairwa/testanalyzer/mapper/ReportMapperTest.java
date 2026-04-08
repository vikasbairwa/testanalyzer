package io.github.vikasbairwa.testanalyzer.mapper;

import io.github.vikasbairwa.testanalyzer.entity.TestRun;
import io.github.vikasbairwa.testanalyzer.entity.TestStatus;
import io.github.vikasbairwa.testanalyzer.model.JaCoCoReport;
import io.github.vikasbairwa.testanalyzer.model.JUnitReport;
import io.github.vikasbairwa.testanalyzer.model.jacoco.JaCoCoCounter;
import io.github.vikasbairwa.testanalyzer.model.junit.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportMapperTest {

    private ReportMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new ReportMapper();
    }

    @Test
    void toTestRun_junitReport_aggregatesSuiteTotals() {
        var cases = List.of(
                new TestCase("testAdd", "CalcTest", 0.05, null, null, null),
                new TestCase("testSub", "CalcTest", 0.08,
                        new TestFailure("expected 5", "AssertionError"), null, null),
                new TestCase("testDiv", "CalcTest", 0.0, null, null, new Skipped("WIP"))
        );
        var suite = new TestSuite("CalcTest", 3, 1, 0, 1, 0.13, "2025-01-01", cases);
        var report = new JUnitReport(List.of(suite));

        TestRun run = mapper.toTestRun(report);

        assertEquals("CalcTest", run.getReportName());
        assertEquals(3, run.getTotalTests());
        assertEquals(1, run.getTotalFailures());
        assertEquals(0, run.getTotalErrors());
        assertEquals(1, run.getTotalSkipped());
        assertEquals(0.13, run.getTotalTimeSecs(), 0.001);
        assertNull(run.getUploadedAt(), "uploadedAt is set by @CreationTimestamp at persist time");
    }

    @Test
    void toTestRun_junitReport_mapsTestCaseStatuses() {
        var cases = List.of(
                new TestCase("pass", "T", 0.01, null, null, null),
                new TestCase("fail", "T", 0.02,
                        new TestFailure("bad value", "AssertionError"), null, null),
                new TestCase("err", "T", 0.03,
                        null, new TestError("NPE", "NullPointerException"), null),
                new TestCase("skip", "T", 0.0, null, null, new Skipped(null))
        );
        var suite = new TestSuite("T", 4, 1, 1, 1, 0.06, null, cases);
        var report = new JUnitReport(List.of(suite));

        TestRun run = mapper.toTestRun(report);

        assertEquals(4, run.getTestCaseResults().size());

        var passed = run.getTestCaseResults().get(0);
        assertEquals(TestStatus.PASSED, passed.getStatus());
        assertNull(passed.getFailureMessage());

        var failed = run.getTestCaseResults().get(1);
        assertEquals(TestStatus.FAILED, failed.getStatus());
        assertEquals("bad value", failed.getFailureMessage());
        assertEquals("AssertionError", failed.getFailureType());

        var errored = run.getTestCaseResults().get(2);
        assertEquals(TestStatus.ERROR, errored.getStatus());
        assertEquals("NPE", errored.getFailureMessage());
        assertEquals("NullPointerException", errored.getFailureType());

        var skipped = run.getTestCaseResults().get(3);
        assertEquals(TestStatus.SKIPPED, skipped.getStatus());
    }

    @Test
    void toTestRun_jacocoReport_mapsCoverageMetrics() {
        var counters = List.of(
                new JaCoCoCounter("INSTRUCTION", 10, 90),
                new JaCoCoCounter("LINE", 5, 45),
                new JaCoCoCounter("BRANCH", 0, 0)
        );
        var report = new JaCoCoReport("my-lib", List.of(), List.of(), counters);

        TestRun run = mapper.toTestRun(report);

        assertEquals("my-lib", run.getReportName());
        assertEquals(0, run.getTotalTests());
        assertEquals(3, run.getCoverageMetrics().size());

        var instrMetric = run.getCoverageMetrics().get(0);
        assertEquals("INSTRUCTION", instrMetric.getCounterType());
        assertEquals(10, instrMetric.getMissed());
        assertEquals(90, instrMetric.getCovered());
        assertEquals(90.0, instrMetric.getCoveragePercentage(), 0.01);

        var branchMetric = run.getCoverageMetrics().get(2);
        assertEquals(0.0, branchMetric.getCoveragePercentage(), 0.01);
    }

    @Test
    void enrichWithCoverage_addsMetricsToExistingRun() {
        var testRun = new TestRun("Suite", 5, 0, 0, 0, 1.0);
        var counters = List.of(new JaCoCoCounter("LINE", 20, 80));
        var report = new JaCoCoReport("proj", List.of(), List.of(), counters);

        mapper.enrichWithCoverage(testRun, report);

        assertEquals(1, testRun.getCoverageMetrics().size());
        assertEquals(80.0, testRun.getCoverageMetrics().getFirst().getCoveragePercentage(), 0.01);
        assertSame(testRun, testRun.getCoverageMetrics().getFirst().getTestRun());
    }

    @Test
    void toTestRun_multipleJUnitSuites_aggregatesAll() {
        var suite1 = new TestSuite("S1", 3, 1, 0, 0, 1.0, null,
                List.of(new TestCase("t1", "S1", 0.5, null, null, null)));
        var suite2 = new TestSuite("S2", 5, 0, 2, 1, 2.0, null,
                List.of(new TestCase("t2", "S2", 0.8, null, null, null)));
        var report = new JUnitReport(List.of(suite1, suite2));

        TestRun run = mapper.toTestRun(report);

        assertEquals(8, run.getTotalTests());
        assertEquals(1, run.getTotalFailures());
        assertEquals(2, run.getTotalErrors());
        assertEquals(1, run.getTotalSkipped());
        assertEquals(3.0, run.getTotalTimeSecs(), 0.001);
        assertEquals(2, run.getTestCaseResults().size());
    }
}
