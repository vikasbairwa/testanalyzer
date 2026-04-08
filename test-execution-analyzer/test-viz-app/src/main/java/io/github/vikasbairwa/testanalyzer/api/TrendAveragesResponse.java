package io.github.vikasbairwa.testanalyzer.api;

import java.util.List;

public record TrendAveragesResponse(
        List<Double> movingAverages
) {}
