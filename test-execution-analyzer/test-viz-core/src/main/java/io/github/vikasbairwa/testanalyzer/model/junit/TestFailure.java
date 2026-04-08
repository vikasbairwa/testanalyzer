package io.github.vikasbairwa.testanalyzer.model.junit;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

public record TestFailure(
        @JacksonXmlProperty(isAttribute = true) String message,
        @JacksonXmlProperty(isAttribute = true) String type
) {}
