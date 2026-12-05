package com.ansh.tai.service;

import com.ansh.tai.domain.entity.Conversation;

import java.util.List;
import java.util.UUID;

public interface ConversationService {
    List<Conversation> listConversations(UUID courseId);
    Conversation createConversation(UUID courseId, String title);
    Conversation renameConversation(UUID id, String title);
    void deleteConversation(UUID id);
}