package io.github.vikasbairwa.testanalyzer.api;

import java.util.List;

public record GateCheckResponse(
        boolean passed,
        List<String> reasons,
        long runId,
        double pss,
        double coverage,
        double minPss,
        double minCoverage
) {}
