package com.bajichowdary.pdfchat.document;

import com.bajichowdary.pdfchat.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TextChunkerTest {
    @Test
    void chunksLongTextWithOverlapAndPreservesContent() {
        TextChunker chunker = new TextChunker(new AppProperties(
                new AppProperties.Uploads(Path.of("uploads"), 1000),
                new AppProperties.Rag(10, 3, 5, 0.6),
                new AppProperties.Cors("http://localhost")));

        List<String> chunks = chunker.split("alpha beta gamma delta epsilon zeta eta theta");

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks.get(0)).endsWith(chunks.get(1).substring(0, 3));
        assertThat(String.join(" ", chunks)).contains("alpha", "theta");
    }

    @Test
    void ignoresBlankTextAndRejectsInvalidOverlap() {
        TextChunker chunker = new TextChunker(new AppProperties(
                new AppProperties.Uploads(Path.of("uploads"), 1000),
                new AppProperties.Rag(10, 2, 5, 0.6),
                new AppProperties.Cors("http://localhost")));

        assertThat(chunker.split(" \n\t ")).isEmpty();
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
                new TextChunker(new AppProperties(
                        new AppProperties.Uploads(Path.of("uploads"), 1000),
                        new AppProperties.Rag(10, 10, 5, 0.6),
                        new AppProperties.Cors("http://localhost"))));
    }
}
