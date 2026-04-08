package io.github.vikasbairwa.testanalyzer.model.jacoco;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

import java.util.List;

public record JaCoCoSourceFile(
        @JacksonXmlProperty(isAttribute = true) String name,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "line")
        List<JaCoCoLine> lines,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "counter")
        List<JaCoCoCounter> counters
) {

    public JaCoCoSourceFile {
        lines = lines != null ? List.copyOf(lines) : List.of();
        counters = counters != null ? List.copyOf(counters) : List.of();
    }
}
