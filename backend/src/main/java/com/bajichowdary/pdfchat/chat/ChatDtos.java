package com.bajichowdary.pdfchat.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ChatDtos {
    private ChatDtos() {
    }

    public record AskRequest(UUID sessionId, @NotBlank @Size(max = 4000) String question,
                             List<UUID> documentIds) {
    }

    public record SourceCitation(UUID documentId, String documentName, int page, String excerpt) {
    }

    public record AskResponse(UUID sessionId, String answer, List<SourceCitation> citations) {
    }

    public record MessageResponse(UUID id, String role, String content, List<SourceCitation> citations,
                                  Instant createdAt) {
    }
}
