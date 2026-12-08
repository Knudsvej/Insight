package dk.insight;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class XmlProposalValidatorTest {
    private final XmlProposalValidator validator = new XmlProposalValidator();

    @Test
    void acceptsTextUpdateAtDeclaredExistingLeaf() {
        String original = "<p:Root xmlns:p=\"urn:test\"><Amount>10</Amount><Note>keep</Note></p:Root>";
        String proposal = "<p:Root xmlns:p=\"urn:test\"><Amount>12</Amount><Note>keep</Note></p:Root>";

        assertDoesNotThrow(() -> validator.validateProposal(original, proposal, List.of("/p:Root[1]/Amount[1]")));
    }

    @Test
    void rejectsNewElementsAndChangedAttributes() {
        String original = "<Root id=\"1\"><Amount>10</Amount></Root>";

        assertThrows(XmlProposalValidator.InvalidProposalException.class,
                () -> validator.validateProposal(original, "<Root id=\"1\"><Amount>10</Amount><New/></Root>", List.of()));
        assertThrows(XmlProposalValidator.InvalidProposalException.class,
                () -> validator.validateProposal(original, "<Root id=\"2\"><Amount>10</Amount></Root>", List.of()));
    }

    @Test
    void rejectsTextChangesOutsideDeclaredPathsAndUnsafeXml() {
        String original = "<Root><Amount>10</Amount><Note>keep</Note></Root>";

        assertThrows(XmlProposalValidator.InvalidProposalException.class,
                () -> validator.validateProposal(original,
                        "<Root><Amount>12</Amount><Note>changed</Note></Root>",
                        List.of("/Root[1]/Amount[1]")));
        assertThrows(XmlProposalValidator.InvalidXmlException.class,
                () -> validator.validateInput("<!DOCTYPE Root [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><Root>&x;</Root>"));
    }

    @Test
    void preservesCommentsAndWhitespaceOnlyLeafValues() {
        assertThrows(XmlProposalValidator.InvalidProposalException.class,
                () -> validator.validateProposal("<Root><!--keep--><Value> </Value></Root>",
                        "<Root><Value></Value></Root>", List.of()));
        assertThrows(XmlProposalValidator.InvalidProposalException.class,
                () -> validator.validateProposal("<Root><!--keep--><Value>1</Value></Root>",
                        "<Root><Value>1</Value></Root>", List.of()));
    }
}
