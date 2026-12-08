package dk.insight;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class XmlInputValidatorTest {
    private final XmlInputValidator validator = new XmlInputValidator();

    @Test
    void acceptsWellFormedXml() {
        assertDoesNotThrow(() -> validator.validateInput(
                "<p:Root xmlns:p=\"urn:test\"><Amount>10</Amount><Note>keep</Note></p:Root>"));
    }

    @Test
    void rejectsUnsafeXml() {
        assertThrows(XmlInputValidator.InvalidXmlException.class,
                () -> validator.validateInput(
                        "<!DOCTYPE Root [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><Root>&x;</Root>"));
    }
}
