package com.bajichowdary.pdfchat.chat;

import com.bajichowdary.pdfchat.config.AppProperties;
import com.bajichowdary.pdfchat.document.DocumentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ChatServiceTest {
    @Test
    void answersWithoutCallingLlmWhenNoDocumentEvidenceIsRetrieved() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        when(builder.build()).thenReturn(chatClient);
        VectorStore vectorStore = mock(VectorStore.class);
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
        ChatSessionRepository sessions = mock(ChatSessionRepository.class);
        when(sessions.findById(any(UUID.class))).thenReturn(Optional.empty());
        ChatMessageRepository messages = mock(ChatMessageRepository.class);
        DocumentRepository documents = mock(DocumentRepository.class);
        AppProperties properties = new AppProperties(
                new AppProperties.Uploads(Path.of("uploads"), 1024),
                new AppProperties.Rag(100, 10, 5, 0.65),
                new AppProperties.Cors("http://localhost"));
        ChatService service = new ChatService(builder, vectorStore, sessions, messages, documents,
                properties, new ObjectMapper());

        var response = service.ask(new ChatDtos.AskRequest(null, "What is in this file?", List.of()));

        assertThat(response.answer()).contains("couldn't find information");
        assertThat(response.citations()).isEmpty();
        verifyNoInteractions(chatClient);
        verify(messages).save(argThat(message -> message.getRole() == MessageRole.ASSISTANT
                && message.getCitationsJson().equals("[]")));
    }
}
