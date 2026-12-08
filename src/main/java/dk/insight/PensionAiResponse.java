package dk.insight;

import java.util.List;

public record PensionAiResponse(String suggestions, String proposedXml, List<String> changedPaths) {
}
