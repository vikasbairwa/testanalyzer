package io.github.vikasbairwa.testanalyzer.model.jacoco;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

import java.util.List;

public record JaCoCoClass(
        @JacksonXmlProperty(isAttribute = true) String name,
        @JacksonXmlProperty(isAttribute = true, localName = "sourcefilename") String sourceFileName,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "method")
        List<JaCoCoMethod> methods,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "counter")
        List<JaCoCoCounter> counters
) {

    public JaCoCoClass {
        methods = methods != null ? List.copyOf(methods) : List.of();
        counters = counters != null ? List.copyOf(counters) : List.of();
    }
}
