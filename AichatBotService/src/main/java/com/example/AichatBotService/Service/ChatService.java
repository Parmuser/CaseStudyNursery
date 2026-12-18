package com.example.AichatBotService.Service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.AichatBotService.Entity.ChatMessage;
import com.example.AichatBotService.Entity.Conversation;
import com.example.AichatBotService.Repository.ChatMessageRepository;
import com.example.AichatBotService.Repository.ConversationRepository;
import com.example.AichatBotService.dto.ChatHistoryResponse;
import com.example.AichatBotService.dto.ChatRequest;
import com.example.AichatBotService.dto.ChatResponse;

import java.util.List;
import java.util.UUID;

@Service
public class ChatService {

    private final MockAIService mockAIService;
    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository chatMessageRepository;

    public ChatService(
            MockAIService mockAIService,
            ConversationRepository conversationRepository,
            ChatMessageRepository chatMessageRepository) {

        this.mockAIService = mockAIService;
        this.conversationRepository = conversationRepository;
        this.chatMessageRepository = chatMessageRepository;
    }

    @Transactional
    public ChatResponse processMessage(ChatRequest request) {

        // 1. Find or create conversation
        Conversation conversation;

        if (request.getConversationId() == null ||
                request.getConversationId().isBlank()) {

            conversation = new Conversation();
            conversation = conversationRepository.save(conversation);

        } else {

            UUID conversationId;

            try {
                conversationId = UUID.fromString(
                        request.getConversationId());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(
                        "Invalid conversation ID");
            }

            conversation = conversationRepository
                    .findById(conversationId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Conversation not found"));
        }

        // 2. Save user message
        ChatMessage userMessage = new ChatMessage();
        userMessage.setConversation(conversation);
        userMessage.setRole("USER");
        userMessage.setContent(request.getMessage());

        chatMessageRepository.save(userMessage);

        // 3. Generate AI response (currently mock)
        String reply = mockAIService.generateResponse(
                request.getMessage());

        // 4. Save assistant response
        ChatMessage assistantMessage = new ChatMessage();
        assistantMessage.setConversation(conversation);
        assistantMessage.setRole("ASSISTANT");
        assistantMessage.setContent(reply);

        chatMessageRepository.save(assistantMessage);

        // 5. Return response
        return new ChatResponse(
                conversation.getId().toString(),
                reply
        );
    }

@Transactional(readOnly = true)
public ChatHistoryResponse getConversationHistory(String id) {

    UUID conversationId = UUID.fromString(id);

    conversationRepository.findById(conversationId)
            .orElseThrow(() ->
                    new IllegalArgumentException(
                            "Conversation not found"));

    List<ChatHistoryResponse.MessageDTO> messages =
            chatMessageRepository
                    .findByConversationIdOrderByCreatedAtAsc(
                            conversationId)
                    .stream()
                    .map(message ->
                            new ChatHistoryResponse.MessageDTO(
                                    message.getRole(),
                                    message.getContent()))
                    .toList();

    return new ChatHistoryResponse(
            conversationId.toString(),
            messages);
}

}
