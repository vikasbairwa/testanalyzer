package io.github.vikasbairwa.testanalyzer.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CoverageMetricTest {

    @Test
    void constructor_validValues_computesPercentage() {
        var metric = new CoverageMetric("LINE", 10, 90);

        assertEquals("LINE", metric.getCounterType());
        assertEquals(10, metric.getMissed());
        assertEquals(90, metric.getCovered());
        assertEquals(90.0, metric.getCoveragePercentage(), 0.01);
    }

    @Test
    void constructor_zeroTotal_yieldsZeroPercentage() {
        var metric = new CoverageMetric("BRANCH", 0, 0);
        assertEquals(0.0, metric.getCoveragePercentage(), 0.01);
    }

    @Test
    void constructor_fullCoverage_yieldsHundredPercent() {
        var metric = new CoverageMetric("INSTRUCTION", 0, 250);
        assertEquals(100.0, metric.getCoveragePercentage(), 0.01);
    }

    @Test
    void constructor_noCoverage_yieldsZeroPercent() {
        var metric = new CoverageMetric("INSTRUCTION", 100, 0);
        assertEquals(0.0, metric.getCoveragePercentage(), 0.01);
    }

    @Test
    void constructor_negativeMissed_throwsException() {
        var ex = assertThrows(IllegalArgumentException.class,
                () -> new CoverageMetric("LINE", -1, 10));
        assertTrue(ex.getMessage().contains("non-negative"));
    }

    @Test
    void constructor_negativeCovered_throwsException() {
        var ex = assertThrows(IllegalArgumentException.class,
                () -> new CoverageMetric("LINE", 10, -1));
        assertTrue(ex.getMessage().contains("non-negative"));
    }

    @Test
    void constructor_halfCoverage() {
        var metric = new CoverageMetric("METHOD", 50, 50);
        assertEquals(50.0, metric.getCoveragePercentage(), 0.01);
    }
}
