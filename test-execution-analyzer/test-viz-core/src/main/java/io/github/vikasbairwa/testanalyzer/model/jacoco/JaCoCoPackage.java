package io.github.vikasbairwa.testanalyzer.model.jacoco;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

import java.util.List;

public record JaCoCoPackage(
        @JacksonXmlProperty(isAttribute = true) String name,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "class")
        List<JaCoCoClass> classes,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "sourcefile")
        List<JaCoCoSourceFile> sourceFiles,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "counter")
        List<JaCoCoCounter> counters
) {

    public JaCoCoPackage {
        classes = classes != null ? List.copyOf(classes) : List.of();
        sourceFiles = sourceFiles != null ? List.copyOf(sourceFiles) : List.of();
        counters = counters != null ? List.copyOf(counters) : List.of();
    }
}
