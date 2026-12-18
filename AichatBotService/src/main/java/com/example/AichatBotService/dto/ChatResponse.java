package com.example.AichatBotService.dto;

public class ChatResponse {

    private String conversationId;
    private String reply;

    public ChatResponse(String conversationId, String reply) {
        this.conversationId = conversationId;
        this.reply = reply;
    }

    public String getConversationId() {
        return conversationId;
    }

    public String getReply() {
        return reply;
    }
}
