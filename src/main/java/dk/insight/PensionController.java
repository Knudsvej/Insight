package dk.insight;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class PensionController {
    private final PensionSuggestionService suggestionService;

    public PensionController(PensionSuggestionService suggestionService) {
        this.suggestionService = suggestionService;
    }

    @PostMapping(path = "/api/pensions/suggestions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PensionSuggestion suggest(@RequestPart("file") MultipartFile file,
                                     @RequestParam("goal") String goal) throws IOException {
        if (goal.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The goal must not be blank.");
        }
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The XML file must not be empty.");
        }

        String xml = new String(file.getBytes(), StandardCharsets.UTF_8);
        return suggestionService.suggest(xml, goal);
    }

    @ExceptionHandler(XmlProposalValidator.InvalidXmlException.class)
    public org.springframework.http.ProblemDetail invalidXml(XmlProposalValidator.InvalidXmlException exception) {
        return org.springframework.http.ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(XmlProposalValidator.InvalidProposalException.class)
    public org.springframework.http.ProblemDetail invalidProposal(
            XmlProposalValidator.InvalidProposalException exception) {
        return org.springframework.http.ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, exception.getMessage());
    }
}
