package com.ansh.tai.service;

import com.ansh.tai.domain.entity.ChatMessage;

import java.util.List;
import java.util.UUID;

public interface ChatService {
    List<ChatMessage> listMessages(UUID conversationId);
    ChatMessage[] send(UUID conversationId, String content, UUID activeDocumentId, Integer activePage);
}