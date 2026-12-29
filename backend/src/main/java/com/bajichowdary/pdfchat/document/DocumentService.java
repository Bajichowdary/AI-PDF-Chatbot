package com.bajichowdary.pdfchat.document;

import com.bajichowdary.pdfchat.config.AppProperties;
import com.bajichowdary.pdfchat.exception.BadRequestException;
import com.bajichowdary.pdfchat.exception.NotFoundException;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.bajichowdary.pdfchat.document.DocumentDtos.DocumentResponse;

@Service
public class DocumentService {
    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final int EMBEDDING_BATCH_SIZE = 100;

    private final DocumentRepository repository;
    private final PdfTextExtractor extractor;
    private final TextChunker chunker;
    private final VectorStore vectorStore;
    private final AppProperties properties;

    public DocumentService(DocumentRepository repository, PdfTextExtractor extractor, TextChunker chunker,
                          VectorStore vectorStore, AppProperties properties) {
        this.repository = repository;
        this.extractor = extractor;
        this.chunker = chunker;
        this.vectorStore = vectorStore;
        this.properties = properties;
    }

    public DocumentResponse upload(MultipartFile file) {
        validate(file);
        String originalName = sanitizeFilename(file.getOriginalFilename());
        UUID id = UUID.randomUUID();
        String storedName = id + ".pdf";
        Path destination = properties.uploads().directory().toAbsolutePath().normalize().resolve(storedName);
        boolean indexingStarted = false;
        boolean persisted = false;
        try {
            Files.createDirectories(destination.getParent());
            file.transferTo(destination);
            List<PageText> pages = extractor.extract(destination);
            if (pages.isEmpty()) {
                throw new BadRequestException("The PDF contains no extractable text.");
            }

            List<Document> chunks = createChunks(id, originalName, pages);
            if (chunks.isEmpty()) {
                throw new BadRequestException("The PDF contains no extractable text.");
            }
            indexingStarted = true;
            for (int start = 0; start < chunks.size(); start += EMBEDDING_BATCH_SIZE) {
                int end = Math.min(start + EMBEDDING_BATCH_SIZE, chunks.size());
                vectorStore.add(chunks.subList(start, end));
            }

            DocumentEntity entity = new DocumentEntity(id, originalName, storedName, PDF_CONTENT_TYPE,
                    file.getSize(), DocumentStatus.READY, Instant.now());
            DocumentEntity saved = repository.save(entity);
            persisted = true;
            return DocumentResponse.from(saved);
        } catch (IOException exception) {
            cleanupIncompleteUpload(id, destination, indexingStarted, exception);
            throw new BadRequestException("The uploaded PDF could not be read.", exception);
        } catch (RuntimeException exception) {
            if (!persisted) {
                cleanupIncompleteUpload(id, destination, indexingStarted, exception);
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> list() {
        return repository.findAllByOrderByUploadedAtDesc().stream().map(DocumentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DocumentResponse get(UUID id) {
        return DocumentResponse.from(find(id));
    }

    @Transactional
    public void delete(UUID id) {
        DocumentEntity document = find(id);
        Path path = properties.uploads().directory().toAbsolutePath().normalize()
                .resolve(document.getStoredFilename());
        vectorStore.delete("document_id == '" + id + "'");
        repository.delete(document);
        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not remove the stored PDF.", exception);
        }
    }

    private DocumentEntity find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Document not found."));
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose a non-empty PDF file.");
        }
        if (file.getSize() > properties.uploads().maxFileSizeBytes()) {
            long maximumMegabytes = (properties.uploads().maxFileSizeBytes() + 1_048_575) / 1_048_576;
            throw new BadRequestException("The PDF exceeds the configured " + maximumMegabytes + " MB upload limit.");
        }
        if (!PDF_CONTENT_TYPE.equalsIgnoreCase(file.getContentType())
                || file.getOriginalFilename() == null
                || !file.getOriginalFilename().toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")) {
            throw new BadRequestException("Only PDF files are accepted.");
        }
        try {
            String header;
            try (var input = file.getInputStream()) {
                header = new String(input.readNBytes(1024), StandardCharsets.US_ASCII);
            }
            if (!header.contains("%PDF-")) {
                throw new BadRequestException("The uploaded file is not a valid PDF.");
            }
        } catch (IOException exception) {
            throw new BadRequestException("The uploaded file could not be read.", exception);
        }
    }

    private List<Document> createChunks(UUID documentId, String filename, List<PageText> pages) {
        List<Document> documents = new ArrayList<>();
        int index = 0;
        for (PageText page : pages) {
            for (String text : chunker.split(page.text())) {
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("document_id", documentId.toString());
                metadata.put("document_name", filename);
                metadata.put("page", page.pageNumber());
                metadata.put("chunk_index", index++);
                documents.add(new Document(text, metadata));
            }
        }
        return documents;
    }

    private String sanitizeFilename(String filename) {
        String name = filename == null ? "document.pdf" : filename.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).trim();
        if (name.isBlank() || name.length() > 255) {
            throw new BadRequestException("The filename must be between 1 and 255 characters.");
        }
        return name;
    }

    private void cleanupIncompleteUpload(UUID documentId, Path destination, boolean indexingStarted,
                                         RuntimeException failure) {
        if (indexingStarted) {
            try {
                vectorStore.delete("document_id == '" + documentId + "'");
            } catch (RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
        }
        try {
            Files.deleteIfExists(destination);
        } catch (IOException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    private void cleanupIncompleteUpload(UUID documentId, Path destination, boolean indexingStarted,
                                         IOException failure) {
        if (indexingStarted) {
            try {
                vectorStore.delete("document_id == '" + documentId + "'");
            } catch (RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
        }
        try {
            Files.deleteIfExists(destination);
        } catch (IOException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }
}
