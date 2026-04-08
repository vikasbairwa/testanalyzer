package io.github.vikasbairwa.testanalyzer.model.jacoco;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

public record SessionInfo(
        @JacksonXmlProperty(isAttribute = true) String id,
        @JacksonXmlProperty(isAttribute = true) long start,
        @JacksonXmlProperty(isAttribute = true) long dump
) {}
