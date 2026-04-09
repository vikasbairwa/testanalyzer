package io.github.vikasbairwa.testanalyzer.model.jacoco;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

public record JaCoCoCounter(
        @JacksonXmlProperty(isAttribute = true) String type,
        @JacksonXmlProperty(isAttribute = true) int missed,
        @JacksonXmlProperty(isAttribute = true) int covered
) {

    /**
     * Calculates percentage coverage for this counter.
     *
     * @return coverage percentage in the range {@code 0.0..100.0}
     */
    public double coveragePercentage() {
        int total = missed + covered;
        return total == 0 ? 0.0 : (covered * 100.0) / total;
    }
}
