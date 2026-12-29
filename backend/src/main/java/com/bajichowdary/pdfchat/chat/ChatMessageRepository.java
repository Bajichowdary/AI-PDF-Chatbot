package com.bajichowdary.pdfchat.chat;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, UUID> {
    List<ChatMessageEntity> findTop12BySessionIdOrderByCreatedAtDesc(UUID sessionId);
    List<ChatMessageEntity> findAllBySessionIdOrderByCreatedAtAsc(UUID sessionId);
}
