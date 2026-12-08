package dk.insight;

import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class PensionSuggestionService {
    private final ChatClient chatClient;
    private final PensionProperties properties;
    private final XmlProposalValidator xmlValidator;

    public PensionSuggestionService(ChatClient.Builder chatClientBuilder, PensionProperties properties,
                                    XmlProposalValidator xmlValidator) {
        this.chatClient = chatClientBuilder.build();
        this.properties = properties;
        this.xmlValidator = xmlValidator;
    }

    public PensionSuggestion suggest(String xml, String goal) {
        xmlValidator.validateInput(xml);

        PensionAiResponse response = chatClient.prompt()
                .system(systemPrompt())
                .user(userPrompt(xml, goal))
                .call()
                .entity(PensionAiResponse.class);

        if (response == null || response.suggestions() == null || response.proposedXml() == null) {
            throw new XmlProposalValidator.InvalidProposalException(
                    "Ollama did not return both suggestions and proposedXml.");
        }

        xmlValidator.validateProposal(xml, response.proposedXml(), response.changedPaths());
        return new PensionSuggestion(response.suggestions(), response.proposedXml());
    }

    private String systemPrompt() {
        return """
                You are a pension data specialist. Analyze the provided customer XML.
                Suggest modifications based strictly on the user's goal.
                RULES:
                %s

                Return a JSON object with exactly these fields:
                - "suggestions": a concise explanation of proposed changes
                - "proposedXml": the complete proposed XML document
                - "changedPaths": an array of element paths whose text values changed
                Use paths in the form /root[1]/element[1], retaining XML prefixes where present.
                Only change text in existing leaf elements. Do not change any other text, elements,
                namespaces, attributes, comments, or processing instructions. If nothing should
                change, return the original XML and an empty changedPaths array.
                """.formatted(String.join("\n", rules()));
    }

    private String userPrompt(String xml, String goal) {
        return """
                User's goal:
                %s

                Customer XML:
                %s
                """.formatted(goal, xml);
    }

    private List<String> rules() {
        return properties.rules() == null ? List.of() : properties.rules();
    }
}
