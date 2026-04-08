package io.github.vikasbairwa.testanalyzer.model.jacoco;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

public record JaCoCoLine(
        @JacksonXmlProperty(isAttribute = true) int nr,
        @JacksonXmlProperty(isAttribute = true) int mi,
        @JacksonXmlProperty(isAttribute = true) int ci,
        @JacksonXmlProperty(isAttribute = true) int mb,
        @JacksonXmlProperty(isAttribute = true) int cb
) {}
