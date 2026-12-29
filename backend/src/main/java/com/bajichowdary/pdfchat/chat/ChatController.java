package com.bajichowdary.pdfchat.chat;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static com.bajichowdary.pdfchat.chat.ChatDtos.*;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatService service;

    public ChatController(ChatService service) {
        this.service = service;
    }

    @Operation(summary = "Answer a question using uploaded PDF documents")
    @PostMapping("/ask")
    @ResponseStatus(HttpStatus.OK)
    public AskResponse ask(@Valid @RequestBody AskRequest request) {
        return service.ask(request);
    }

    @GetMapping("/history/{sessionId}")
    public List<MessageResponse> history(@PathVariable UUID sessionId) {
        return service.history(sessionId);
    }
}
