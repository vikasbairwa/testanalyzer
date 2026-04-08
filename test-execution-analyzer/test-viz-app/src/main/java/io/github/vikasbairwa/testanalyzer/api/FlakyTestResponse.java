package io.github.vikasbairwa.testanalyzer.api;

public record FlakyTestResponse(
        String testName,
        int statusFlipCount,
        String stabilityScore,
        double pss
) {}
