package io.github.vikasbairwa.testanalyzer.mapper;

import io.github.vikasbairwa.testanalyzer.entity.CoverageMetric;
import io.github.vikasbairwa.testanalyzer.entity.TestCaseResult;
import io.github.vikasbairwa.testanalyzer.entity.TestRun;
import io.github.vikasbairwa.testanalyzer.entity.TestStatus;
import io.github.vikasbairwa.testanalyzer.model.JaCoCoReport;
import io.github.vikasbairwa.testanalyzer.model.JUnitReport;
import io.github.vikasbairwa.testanalyzer.model.ParsedReport;
import io.github.vikasbairwa.testanalyzer.model.jacoco.JaCoCoCounter;
import io.github.vikasbairwa.testanalyzer.model.junit.Skipped;
import io.github.vikasbairwa.testanalyzer.model.junit.TestCase;
import io.github.vikasbairwa.testanalyzer.model.junit.TestError;
import io.github.vikasbairwa.testanalyzer.model.junit.TestFailure;
import io.github.vikasbairwa.testanalyzer.model.junit.TestSuite;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ReportMapper {

    /**
     * Converts any {@link ParsedReport} into a persistable {@link TestRun}
     * using exhaustive pattern matching on the sealed hierarchy.
     */
    public TestRun toTestRun(ParsedReport report) {
        return switch (report) {
            case JUnitReport(var suites) -> mapJUnitReport(suites);
            case JaCoCoReport(var name, _, _, var counters) -> mapJaCoCoReport(name, counters);
        };
    }

    /**
     * Enriches an existing {@link TestRun} with coverage data from a JaCoCo report.
     * Use when JUnit and JaCoCo reports belong to the same run.
     */
    public void enrichWithCoverage(TestRun testRun, JaCoCoReport report) {
        report.counters().stream()
                .map(c -> new CoverageMetric(c.type(), c.missed(), c.covered()))
                .forEach(testRun::addCoverageMetric);
    }

    private TestRun mapJUnitReport(List<TestSuite> suites) {
        int totalTests = suites.stream().mapToInt(TestSuite::tests).sum();
        int totalFailures = suites.stream().mapToInt(TestSuite::failures).sum();
        int totalErrors = suites.stream().mapToInt(TestSuite::errors).sum();
        int totalSkipped = suites.stream().mapToInt(TestSuite::skipped).sum();
        double totalTime = suites.stream().mapToDouble(TestSuite::time).sum();

        String reportName = suites.stream()
                .map(TestSuite::name)
                .findFirst()
                .orElse("Unknown");

        var testRun = new TestRun(reportName, totalTests, totalFailures,
                totalErrors, totalSkipped, totalTime);

        suites.stream()
                .flatMap(suite -> suite.testCases().stream())
                .map(this::mapTestCase)
                .forEach(testRun::addTestCaseResult);

        return testRun;
    }

    private TestRun mapJaCoCoReport(String name, List<JaCoCoCounter> counters) {
        var testRun = new TestRun(name, 0, 0, 0, 0, 0.0);

        counters.stream()
                .map(c -> new CoverageMetric(c.type(), c.missed(), c.covered()))
                .forEach(testRun::addCoverageMetric);

        return testRun;
    }

    /**
     * Maps a parsed {@link TestCase} record into a {@link TestCaseResult} entity
     * using guarded pattern matching to determine status and extract failure details.
     */
    private TestCaseResult mapTestCase(TestCase testCase) {
        return switch (testCase) {
            case TestCase tc when tc.failed() ->
                    new TestCaseResult(tc.name(), tc.classname(), tc.time(),
                            TestStatus.FAILED, tc.failure().message(), tc.failure().type());
            case TestCase tc when tc.errored() ->
                    new TestCaseResult(tc.name(), tc.classname(), tc.time(),
                            TestStatus.ERROR, tc.error().message(), tc.error().type());
            case TestCase tc when tc.wasSkipped() ->
                    new TestCaseResult(tc.name(), tc.classname(), tc.time(),
                            TestStatus.SKIPPED, null, null);
            default -> new TestCaseResult(testCase.name(), testCase.classname(),
                    testCase.time(), TestStatus.PASSED, null, null);
        };
    }
}
