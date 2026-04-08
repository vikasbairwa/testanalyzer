package io.github.vikasbairwa.testanalyzer.api;

public record AlertNotification(
        String testName,
        double pss,
        String message,
        String timestamp
) {}
