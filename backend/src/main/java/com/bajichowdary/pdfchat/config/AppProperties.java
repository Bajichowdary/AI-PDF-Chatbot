package com.bajichowdary.pdfchat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Uploads uploads, Rag rag, Cors cors) {
    public record Uploads(Path directory, long maxFileSizeBytes) {
    }

    public record Rag(int chunkSize, int chunkOverlap, int topK, double similarityThreshold) {
    }

    public record Cors(String allowedOrigin) {
    }
}
