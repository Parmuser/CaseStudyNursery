package com.example.AichatBotService.Service;

import org.springframework.stereotype.Service;

import com.example.AichatBotService.dto.ChatRequest;
import com.example.AichatBotService.dto.ChatResponse;

import java.util.UUID;

@Service
public class ChatService {

    private final MockAIService mockAIService;

    public ChatService(MockAIService mockAIService) {
        this.mockAIService = mockAIService;
    }

    public ChatResponse processMessage(ChatRequest request) {

        String conversationId = request.getConversationId();

        if (conversationId == null || conversationId.isBlank()) {
            conversationId = UUID.randomUUID().toString();
        }

        String reply = mockAIService.generateResponse(
                request.getMessage()
        );

        return new ChatResponse(conversationId, reply);
    }
}

