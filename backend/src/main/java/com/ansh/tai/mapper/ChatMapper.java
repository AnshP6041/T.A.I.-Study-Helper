package com.ansh.tai.mapper;

import com.ansh.tai.domain.dto.ConversationDto;
import com.ansh.tai.domain.dto.MessageDto;
import com.ansh.tai.domain.entity.ChatMessage;
import com.ansh.tai.domain.entity.Conversation;

public interface ChatMapper {
    ConversationDto toDto(Conversation conversation);
    MessageDto toDto(ChatMessage message);
}