package com.example.AichatBotService.dto;


import java.util.List;

public class ChatHistoryResponse {

    private String conversationId;
    private List<MessageDTO> messages;

    public ChatHistoryResponse(
            String conversationId,
            List<MessageDTO> messages) {
        this.conversationId = conversationId;
        this.messages = messages;
    }

    public String getConversationId() {
        return conversationId;
    }

    public List<MessageDTO> getMessages() {
        return messages;
    }

    public static class MessageDTO {

        private String role;
        private String content;

        public MessageDTO(String role, String content) {
            this.role = role;
            this.content = content;
        }

        public String getRole() {
            return role;
        }

        public String getContent() {
            return content;
        }
    }
}

