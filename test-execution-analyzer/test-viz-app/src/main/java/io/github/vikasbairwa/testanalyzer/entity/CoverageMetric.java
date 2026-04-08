package io.github.vikasbairwa.testanalyzer.entity;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Table(name = "coverage_metrics")
@Getter
public class CoverageMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_run_id", nullable = false)
    private TestRun testRun;

    @Column(nullable = false)
    private String counterType;

    private int missed;
    private int covered;

    @Column(nullable = false)
    private double coveragePercentage;

    protected CoverageMetric() {}

    /**
     * JEP 482 — Flexible Constructor Bodies: validates inputs and computes the
     * derived {@code coveragePercentage} <em>before</em> delegating via {@code this(...)}.
     * Pre-JEP-482 Java required {@code this(...)} to be the first statement.
     */
    public CoverageMetric(String counterType, int missed, int covered) {
        if (missed < 0 || covered < 0) {
            throw new IllegalArgumentException(
                    "Counter values must be non-negative: missed=%d, covered=%d"
                            .formatted(missed, covered));
        }
        int total = missed + covered;
        double percentage = total == 0 ? 0.0 : (covered * 100.0) / total;
        this(counterType, missed, covered, percentage);
    }

    private CoverageMetric(String counterType, int missed, int covered, double coveragePercentage) {
        if (coveragePercentage < 0 || coveragePercentage > 100) {
            throw new IllegalArgumentException(
                    "Coverage percentage must be between 0 and 100, got: %.2f"
                            .formatted(coveragePercentage));
        }
        this.counterType = counterType;
        this.missed = missed;
        this.covered = covered;
        this.coveragePercentage = coveragePercentage;
    }

    void setTestRun(TestRun testRun) {
        this.testRun = testRun;
    }
}
