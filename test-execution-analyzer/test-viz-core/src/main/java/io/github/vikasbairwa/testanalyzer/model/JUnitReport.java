package io.github.vikasbairwa.testanalyzer.model;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;
import io.github.vikasbairwa.testanalyzer.model.junit.TestSuite;

import java.util.List;

@JacksonXmlRootElement(localName = "testsuites")
public record JUnitReport(
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "testsuite")
        List<TestSuite> testSuites
) implements ParsedReport {

    public JUnitReport {
        testSuites = testSuites != null ? List.copyOf(testSuites) : List.of();
    }
}
