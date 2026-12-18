package com.example.AichatBotService.Repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.AichatBotService.Entity.Conversation;

import java.util.UUID;

public interface ConversationRepository
        extends JpaRepository<Conversation, UUID> {
}
