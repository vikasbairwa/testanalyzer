package io.github.vikasbairwa.testanalyzer.model.junit;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

public record Skipped(
        @JacksonXmlProperty(isAttribute = true) String message
) {}
