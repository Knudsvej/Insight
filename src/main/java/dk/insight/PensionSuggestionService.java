package dk.insight;

import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class PensionSuggestionService {
    private final ChatClient chatClient;
    private final PensionProperties properties;
    private final XmlInputValidator xmlValidator;

    public PensionSuggestionService(ChatClient.Builder chatClientBuilder, PensionProperties properties,
                                    XmlInputValidator xmlValidator) {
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

        if (response == null || response.suggestions() == null || response.suggestions().isBlank()) {
            throw new IllegalStateException("Ollama did not return pension agreement suggestions.");
        }

        return new PensionSuggestion(response.suggestions());
    }

    private String systemPrompt() {
        return """
                You are a professional pension advisor reviewing the pension agreements described
                in the provided customer XML. Analyze the agreements and suggest suitable changes
                based on the user's goal, as an advisor would in a client review.
                RULES:
                %s

                Treat the XML as read-only source material. Never edit, transform, or reproduce
                the XML, and never claim that an agreement has been changed. Return only actionable
                recommendations in the "suggestions" field, identifying the relevant agreement
                or detail from the XML, the rationale, and any important trade-offs or follow-up
                questions. Base recommendations only on information present in the XML and user's
                goal; do not invent customer circumstances, product terms, or expected outcomes.
                If information is insufficient to recommend a change, state what should be clarified.
                Make clear that recommendations are for discussion with the customer's pension
                provider and do not replace individualized regulated financial advice.
                Return a JSON object with exactly one field:
                - "suggestions": a concise, client-friendly review of the agreements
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
