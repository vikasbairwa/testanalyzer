package io.github.vikasbairwa.testanalyzer.model.jacoco;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

import java.util.List;

public record JaCoCoMethod(
        @JacksonXmlProperty(isAttribute = true) String name,
        @JacksonXmlProperty(isAttribute = true) String desc,
        @JacksonXmlProperty(isAttribute = true) int line,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "counter")
        List<JaCoCoCounter> counters
) {

    public JaCoCoMethod {
        counters = counters != null ? List.copyOf(counters) : List.of();
    }
}
