package dev.regressionlab.testmanagement.infra.junit;

import dev.regressionlab.testmanagement.application.port.JunitReportReader;
import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.Text;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportError;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.JunitTestResult;
import java.io.ByteArrayInputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.springframework.stereotype.Component;

@Component
public final class StaxJunitReportReader implements JunitReportReader {
    private static final int MAX_DEPTH = 64;
    private static final int MAX_TESTS = 2000;

    @Override
    public List<JunitTestResult> read(byte[] xml) {
        try {
            var reader = factory().createXMLStreamReader(new ByteArrayInputStream(xml));
            try {
                return readTests(reader);
            } finally {
                reader.close();
            }
        } catch (XMLStreamException invalid) {
            throw new InvalidReport(ImportError.Code.JUNIT_XML_INVALID);
        }
    }

    private static XMLInputFactory factory() {
        var factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setXMLResolver((publicId, systemId, baseUri, namespace) -> {
            throw new XMLStreamException("External XML resources are disabled.");
        });
        return factory;
    }

    private static List<JunitTestResult> readTests(XMLStreamReader reader) throws XMLStreamException {
        var elements = new ArrayDeque<String>();
        var tests = new ArrayList<JunitTestResult>();
        ParsedTest current = null;
        while (reader.hasNext()) {
            switch (reader.next()) {
                case XMLStreamConstants.DTD, XMLStreamConstants.ENTITY_REFERENCE ->
                        throw new InvalidReport(ImportError.Code.JUNIT_XML_INVALID);
                case XMLStreamConstants.START_ELEMENT -> {
                    String name = reader.getLocalName();
                    if (elements.isEmpty() && !"testsuite".equals(name) && !"testsuites".equals(name)) {
                        throw new InvalidReport(ImportError.Code.JUNIT_REPORT_UNSUPPORTED);
                    }
                    String parent = elements.peek();
                    elements.push(name);
                    if (elements.size() > MAX_DEPTH) {
                        throw new InvalidReport(ImportError.Code.JUNIT_REPORT_LIMIT);
                    }
                    if (current == null && "testsuite".equals(parent) && "testcase".equals(name)) {
                        if (tests.size() == MAX_TESTS) {
                            throw new InvalidReport(ImportError.Code.JUNIT_REPORT_LIMIT);
                        }
                        current = new ParsedTest(elements.size(), identity(reader.getAttributeValue(null, "classname")),
                                identity(reader.getAttributeValue(null, "name")));
                    } else if (current != null && elements.size() == current.depth + 1) {
                        current.recordMarker(name, reader.getAttributeValue(null, "message"));
                    }
                }
                case XMLStreamConstants.END_ELEMENT -> {
                    if (current != null && elements.size() == current.depth) {
                        tests.add(current.result(tests.size() + 1));
                        current = null;
                    }
                    elements.pop();
                }
                default -> {
                    // Only test identities, result elements and their bounded notes are part of the report.
                }
            }
        }
        if (tests.isEmpty()) {
            throw new InvalidReport(ImportError.Code.JUNIT_REPORT_UNSUPPORTED);
        }
        return List.copyOf(tests);
    }

    private static String identity(String value) {
        if (value == null || value.codePoints().anyMatch(Character::isISOControl)) {
            return null;
        }
        try {
            return Text.optional(value, "identity", 256);
        } catch (DomainException invalid) {
            return null;
        }
    }

    private static String note(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.codePoints()
                .filter(point -> !Character.isISOControl(point) || point == '\n' || point == '\t' || point == '\r')
                .limit(1000)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
        return Text.optional(cleaned, "note", 1000);
    }

    private static final class ParsedTest {
        private final int depth;
        private final String className;
        private final String testName;
        private boolean skipped;
        private boolean failed;
        private String failureNote;

        private ParsedTest(int depth, String className, String testName) {
            this.depth = depth;
            this.className = className;
            this.testName = testName;
        }

        private void recordMarker(String name, String message) {
            if ("skipped".equals(name)) {
                skipped = true;
            } else if ("failure".equals(name) || "error".equals(name)) {
                failed = true;
                if (failureNote == null) {
                    failureNote = note(message);
                }
            }
        }

        private JunitTestResult result(int position) {
            if (skipped) {
                return new JunitTestResult(position, className, testName, JunitTestResult.Status.SKIPPED, null);
            }
            if (failed) {
                String detail = failureNote == null ? "Failure reported by JUnit." : failureNote;
                return new JunitTestResult(position, className, testName, JunitTestResult.Status.FAILED, detail);
            }
            return new JunitTestResult(position, className, testName, JunitTestResult.Status.PASSED, null);
        }
    }
}
