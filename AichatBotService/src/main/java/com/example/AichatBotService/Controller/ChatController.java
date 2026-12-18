package com.example.AichatBotService.Controller;


import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.example.AichatBotService.Service.ChatService;
import com.example.AichatBotService.dto.ChatHistoryResponse;
import com.example.AichatBotService.dto.ChatRequest;
import com.example.AichatBotService.dto.ChatResponse;

@RestController
@RequestMapping("/api/ai")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(
            @Valid @RequestBody ChatRequest request) {

        ChatResponse response =
                chatService.processMessage(request);

        return ResponseEntity.ok(response);
    }
    

@GetMapping("/conversations/{conversationId}/messages")
public ResponseEntity<ChatHistoryResponse> getHistory(
        @PathVariable String conversationId) {

    return ResponseEntity.ok(
            chatService.getConversationHistory(conversationId));
}

}

