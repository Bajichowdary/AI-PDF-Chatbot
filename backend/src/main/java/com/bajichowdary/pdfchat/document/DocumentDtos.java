package com.bajichowdary.pdfchat.document;

import java.time.Instant;
import java.util.UUID;

public final class DocumentDtos {
    private DocumentDtos() {
    }

    public record DocumentResponse(UUID id, String filename, String contentType, long sizeBytes,
                                   DocumentStatus status, Instant uploadedAt) {
        public static DocumentResponse from(DocumentEntity document) {
            return new DocumentResponse(document.getId(), document.getOriginalFilename(),
                    document.getContentType(), document.getSizeBytes(), document.getStatus(),
                    document.getUploadedAt());
        }
    }
}
