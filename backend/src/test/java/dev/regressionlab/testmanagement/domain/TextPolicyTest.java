package dev.regressionlab.testmanagement.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextPolicyTest {
    @Test
    void rejectsInvalidUnicodeAndControls() {
        for (char invalid : new char[]{0, 7, 11, 12, 31, 127, 0x85, 0xd800, 0xdfff}) {
            assertThatExceptionOfType(DomainException.class)
                    .isThrownBy(() -> Text.optional("before" + invalid + "after", "note", 1000))
                    .extracting(DomainException::field).isEqualTo("note");
        }
    }

    @Test
    void countsCodePointsAndKeepsInnerFormatting() {
        assertThat(Text.required("\u00a0\t🙂\n\r\tNext\u2003", "steps[0]", 20))
                .isEqualTo("🙂\n\r\tNext");
        assertThat(Text.optional("\u00a0\u2003\n", "note", 10)).isNull();
        assertThat(Text.required("🙂", "title", 1)).isEqualTo("🙂");
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> Text.required("🙂 ", "title", 1))
                .extracting(DomainException::field).isEqualTo("title");
    }

    @Test
    void validatesOptionalDefectReference() {
        assertThat(Text.defectUrl(null)).isNull();
        assertThat(Text.defectUrl("https://example.com/defeitos/42")).endsWith("/42");
        for (String invalid : List.of("", "/issues/42", "ftp://example.com/42", "https://user@example.com/42",
                "https://example.com/a b", " https://example.com/42", "https://example.com/" + "a".repeat(500),
                "https://example.com:65536/42", "https://example.com/42" + (char) 0xd800)) {
            assertThatExceptionOfType(DomainException.class)
                    .isThrownBy(() -> Text.defectUrl(invalid))
                    .extracting(DomainException::field).isEqualTo("defectUrl");
        }
    }
}
