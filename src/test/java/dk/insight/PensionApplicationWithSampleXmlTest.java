package dk.insight;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PensionApplicationWithSampleXmlTest {
    @Test
    void acceptsSampleXmlThroughSuggestionEndpoint() throws Exception {
        Path xmlPath = Path.of(System.getProperty("pension.test.xml", "transaktion 110.xml"))
                .toAbsolutePath()
                .normalize();
        Assumptions.assumeTrue(Files.isRegularFile(xmlPath),
                "Set -Dpension.test.xml to the sample XML file path.");
        String xml = Files.readString(xmlPath, StandardCharsets.UTF_8);

        ChatClient.Builder chatClientBuilder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec request = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(request);
        when(request.system(anyString())).thenReturn(request);
        when(request.user(anyString())).thenReturn(request);
        when(request.call()).thenReturn(response);
        when(response.entity(PensionAiResponse.class))
                .thenReturn(new PensionAiResponse("Review the contribution level with the provider."));

        PensionSuggestionService service = new PensionSuggestionService(
                chatClientBuilder, new PensionProperties(List.of("Preserve the XML structure.")),
                new XmlInputValidator());
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PensionController(service)).build();
        MockMultipartFile file = new MockMultipartFile(
                "file", xmlPath.getFileName().toString(), "application/xml", xml.getBytes(StandardCharsets.UTF_8));

        String goal = "Review the report and suggest changes only if needed.";
        mockMvc.perform(multipart("/api/pensions/suggestions")
                        .file(file)
                        .param("goal", goal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions").value("Review the contribution level with the provider."))
                .andExpect(jsonPath("$.proposedXml").doesNotExist());

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        verify(request).user(userPrompt.capture());
        verify(request).system(systemPrompt.capture());
        assertTrue(userPrompt.getValue().contains(goal));
        assertTrue(userPrompt.getValue().contains(xml));
        assertTrue(systemPrompt.getValue().contains("Never edit, transform, or reproduce"));
        assertTrue(systemPrompt.getValue().contains("professional pension advisor"));
    }
}
