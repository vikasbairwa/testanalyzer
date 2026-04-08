package io.github.vikasbairwa.testanalyzer.model.junit;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

import java.util.List;

@JacksonXmlRootElement(localName = "testsuite")
public record TestSuite(
        @JacksonXmlProperty(isAttribute = true) String name,
        @JacksonXmlProperty(isAttribute = true) int tests,
        @JacksonXmlProperty(isAttribute = true) int failures,
        @JacksonXmlProperty(isAttribute = true) int errors,
        @JacksonXmlProperty(isAttribute = true) int skipped,
        @JacksonXmlProperty(isAttribute = true) double time,
        @JacksonXmlProperty(isAttribute = true) String timestamp,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "testcase")
        List<TestCase> testCases
) {

    public TestSuite {
        testCases = testCases != null ? List.copyOf(testCases) : List.of();
    }
}
