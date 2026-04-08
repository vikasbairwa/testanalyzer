package io.github.vikasbairwa.testanalyzer.model;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;
import io.github.vikasbairwa.testanalyzer.model.jacoco.JaCoCoCounter;
import io.github.vikasbairwa.testanalyzer.model.jacoco.JaCoCoPackage;
import io.github.vikasbairwa.testanalyzer.model.jacoco.SessionInfo;

import java.util.List;

@JacksonXmlRootElement(localName = "report")
public record JaCoCoReport(
        @JacksonXmlProperty(isAttribute = true) String name,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "sessioninfo")
        List<SessionInfo> sessionInfos,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "package")
        List<JaCoCoPackage> packages,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "counter")
        List<JaCoCoCounter> counters
) implements ParsedReport {

    public JaCoCoReport {
        sessionInfos = sessionInfos != null ? List.copyOf(sessionInfos) : List.of();
        packages = packages != null ? List.copyOf(packages) : List.of();
        counters = counters != null ? List.copyOf(counters) : List.of();
    }
}
