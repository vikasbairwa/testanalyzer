package io.github.vikasbairwa.testanalyzer.entity;

import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "test_runs")
@Getter
public class TestRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String reportName;

    private int totalTests;
    private int totalFailures;
    private int totalErrors;
    private int totalSkipped;
    private double totalTimeSecs;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime uploadedAt;

    @OneToMany(mappedBy = "testRun", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<TestCaseResult> testCaseResults = new ArrayList<>();

    @OneToMany(mappedBy = "testRun", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<CoverageMetric> coverageMetrics = new ArrayList<>();

    protected TestRun() {}

    public TestRun(String reportName, int totalTests, int totalFailures,
                   int totalErrors, int totalSkipped, double totalTimeSecs) {
        this.reportName = reportName;
        this.totalTests = totalTests;
        this.totalFailures = totalFailures;
        this.totalErrors = totalErrors;
        this.totalSkipped = totalSkipped;
        this.totalTimeSecs = totalTimeSecs;
    }

    public void addTestCaseResult(TestCaseResult result) {
        testCaseResults.add(result);
        result.setTestRun(this);
    }

    public void addCoverageMetric(CoverageMetric metric) {
        coverageMetrics.add(metric);
        metric.setTestRun(this);
    }
}
