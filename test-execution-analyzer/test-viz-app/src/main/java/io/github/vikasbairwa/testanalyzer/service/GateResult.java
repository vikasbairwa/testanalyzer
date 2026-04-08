package io.github.vikasbairwa.testanalyzer.service;

import java.util.List;

public sealed interface GateResult permits GatePassed, GateFailed {
    long runId();

    double pss();

    double coverage();

    double minPss();

    double minCoverage();
}

record GatePassed(
        long runId,
        double pss,
        double coverage,
        double minPss,
        double minCoverage
) implements GateResult {
}

record GateFailed(
        long runId,
        double pss,
        double coverage,
        double minPss,
        double minCoverage,
        List<String> reasons
) implements GateResult {
}
