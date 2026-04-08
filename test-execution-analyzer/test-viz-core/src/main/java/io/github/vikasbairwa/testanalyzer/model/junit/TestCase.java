package io.github.vikasbairwa.testanalyzer.model.junit;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

public record TestCase(
        @JacksonXmlProperty(isAttribute = true) String name,
        @JacksonXmlProperty(isAttribute = true) String classname,
        @JacksonXmlProperty(isAttribute = true) double time,
        TestFailure failure,
        TestError error,
        Skipped skipped
) {

    public boolean passed() {
        return failure == null && error == null && skipped == null;
    }

    public boolean failed() {
        return failure != null;
    }

    public boolean errored() {
        return error != null;
    }

    public boolean wasSkipped() {
        return skipped != null;
    }
}
