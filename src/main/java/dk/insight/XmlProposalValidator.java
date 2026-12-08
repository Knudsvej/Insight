package dk.insight;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.springframework.stereotype.Component;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

@Component
public class XmlProposalValidator {
    public void validateInput(String xml) {
        parse(xml);
    }

    public void validateProposal(String originalXml, String proposedXml, List<String> changedPaths) {
        if (changedPaths == null) {
            throw new InvalidProposalException("The model response did not include changedPaths.");
        }

        Document original = parse(originalXml);
        Document proposal;
        try {
            proposal = parse(proposedXml);
        } catch (InvalidXmlException e) {
            throw new InvalidProposalException("Ollama returned invalid XML.");
        }
        Set<String> allowedChanges = new HashSet<>(changedPaths);
        Set<String> leafPaths = new HashSet<>();

        List<Node> originalChildren = significantChildren(original);
        List<Node> proposalChildren = significantChildren(proposal);
        if (originalChildren.size() != proposalChildren.size()) {
            throw new InvalidProposalException("The proposal changed XML document nodes.");
        }
        for (int i = 0; i < originalChildren.size(); i++) {
            Node originalChild = originalChildren.get(i);
            Node proposalChild = proposalChildren.get(i);
            if (originalChild instanceof Element originalRoot && proposalChild instanceof Element proposalRoot) {
                compareElements(originalRoot, proposalRoot, "/" + originalRoot.getNodeName() + "[1]",
                        allowedChanges, leafPaths);
            } else if (originalChild.getNodeType() != proposalChild.getNodeType()
                    || !originalChild.getNodeName().equals(proposalChild.getNodeName())
                    || !java.util.Objects.equals(originalChild.getNodeValue(), proposalChild.getNodeValue())) {
                throw new InvalidProposalException("The proposal changed an unrelated XML document node.");
            }
        }

        if (!leafPaths.containsAll(allowedChanges)) {
            throw new InvalidProposalException("The proposal listed a changed path that is not an existing leaf element.");
        }
    }

    private Document parse(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler() {
                @Override
                public void error(SAXParseException exception) throws SAXException {
                    throw exception;
                }

                @Override
                public void fatalError(SAXParseException exception) throws SAXException {
                    throw exception;
                }
            });
            return builder.parse(new InputSource(new StringReader(xml)));
        } catch (ParserConfigurationException | SAXException | java.io.IOException e) {
            throw new InvalidXmlException("The XML is invalid or unsafe.", e);
        }
    }

    private void compareElements(Element original, Element proposal, String path,
                                 Set<String> allowedChanges, Set<String> leafPaths) {
        if (!original.getNodeName().equals(proposal.getNodeName())
                || !attributes(original).equals(attributes(proposal))) {
            throw new InvalidProposalException("The proposal changed an XML element, namespace, or attribute.");
        }

        List<Node> originalChildren = significantChildren(original);
        List<Node> proposalChildren = significantChildren(proposal);
        boolean hasElementChildren = originalChildren.stream().anyMatch(Element.class::isInstance);
        if (originalChildren.size() != proposalChildren.size()) {
            throw new InvalidProposalException("The proposal added or removed XML nodes.");
        }
        if (!hasElementChildren) {
            leafPaths.add(path);
        }

        Map<String, Integer> siblingIndexes = new TreeMap<>();
        for (int i = 0; i < originalChildren.size(); i++) {
            Node originalChild = originalChildren.get(i);
            Node proposalChild = proposalChildren.get(i);
            if (originalChild instanceof Element originalElement && proposalChild instanceof Element proposalElement) {
                String name = originalElement.getNodeName();
                int index = siblingIndexes.merge(name, 1, Integer::sum);
                compareElements(originalElement, proposalElement, path + "/" + name + "[" + index + "]",
                        allowedChanges, leafPaths);
            } else if (isText(originalChild) && isText(proposalChild)) {
                if (!originalChild.getNodeValue().equals(proposalChild.getNodeValue())
                        && (!allowedChanges.contains(path) || hasElementChildren)) {
                    throw new InvalidProposalException("The proposal changed text outside its declared changedPaths.");
                }
            } else if (originalChild.getNodeType() != proposalChild.getNodeType()
                    || !originalChild.getNodeName().equals(proposalChild.getNodeName())
                    || !java.util.Objects.equals(originalChild.getNodeValue(), proposalChild.getNodeValue())) {
                throw new InvalidProposalException("The proposal changed an unrelated XML node.");
            }
        }
    }

    private Map<String, String> attributes(Element element) {
        Map<String, String> attributes = new TreeMap<>();
        NamedNodeMap nodes = element.getAttributes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Attr attribute = (Attr) nodes.item(i);
            attributes.put(attribute.getName(), attribute.getValue());
        }
        return attributes;
    }

    private List<Node> significantChildren(Node parent) {
        List<Node> children = new ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        boolean hasElementChildren = false;
        for (int i = 0; i < nodes.getLength(); i++) {
            if (nodes.item(i) instanceof Element) {
                hasElementChildren = true;
                break;
            }
        }
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node instanceof Element || node.getNodeType() == Node.COMMENT_NODE
                    || node.getNodeType() == Node.PROCESSING_INSTRUCTION_NODE
                    || (isText(node) && (!hasElementChildren || !node.getNodeValue().isBlank()))) {
                children.add(node);
            }
        }
        return children;
    }

    private boolean isText(Node node) {
        return node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE;
    }

    public static class InvalidXmlException extends RuntimeException {
        public InvalidXmlException(String message) {
            super(message);
        }

        public InvalidXmlException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static class InvalidProposalException extends RuntimeException {
        public InvalidProposalException(String message) {
            super(message);
        }
    }
}
