package com.bajichowdary.pdfchat.chat;

import com.bajichowdary.pdfchat.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static com.bajichowdary.pdfchat.chat.ChatDtos.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatController.class)
@Import(ChatControllerIntegrationTest.PropertiesConfiguration.class)
class ChatControllerIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ChatService chatService;

    @Test
    void askEndpointReturnsAnswerAndStructuredCitations() throws Exception {
        UUID sessionId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        when(chatService.ask(any())).thenReturn(new AskResponse(sessionId, "The report lists three findings.",
                List.of(new SourceCitation(documentId, "report.pdf", 4, "Three findings are listed."))));

        mockMvc.perform(post("/api/chat/ask")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"question":"How many findings are listed?","documentIds":["%s"]}
                                """.formatted(documentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value(sessionId.toString()))
                .andExpect(jsonPath("$.answer").value("The report lists three findings."))
                .andExpect(jsonPath("$.citations[0].documentName").value("report.pdf"))
                .andExpect(jsonPath("$.citations[0].page").value(4));
    }

    @Test
    void askEndpointRejectsBlankQuestionsBeforeCallingService() throws Exception {
        mockMvc.perform(post("/api/chat/ask")
                        .contentType(APPLICATION_JSON)
                        .content("{\"question\":\"  \"}"))
                .andExpect(status().isBadRequest());

        verify(chatService, org.mockito.Mockito.never()).ask(any());
    }

    @TestConfiguration
    static class PropertiesConfiguration {
        @Bean
        AppProperties appProperties() {
            return new AppProperties(
                    new AppProperties.Uploads(Path.of("uploads"), 20_971_520),
                    new AppProperties.Rag(1200, 200, 5, 0.65),
                    new AppProperties.Cors("http://localhost:5173"));
        }
    }
}
