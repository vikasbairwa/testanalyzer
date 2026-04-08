package io.github.vikasbairwa.testanalyzer.entity;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Table(name = "test_case_results")
@Getter
public class TestCaseResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_run_id", nullable = false)
    private TestRun testRun;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String className;

    private double durationSecs;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TestStatus status;

    private String failureMessage;
    private String failureType;

    protected TestCaseResult() {}

    public TestCaseResult(String name, String className, double durationSecs,
                          TestStatus status, String failureMessage, String failureType) {
        this.name = name;
        this.className = className;
        this.durationSecs = durationSecs;
        this.status = status;
        this.failureMessage = failureMessage;
        this.failureType = failureType;
    }

    void setTestRun(TestRun testRun) {
        this.testRun = testRun;
    }
}
