package com.ansh.tai.mapper.impl;

import com.ansh.tai.domain.dto.ConversationDto;
import com.ansh.tai.domain.dto.MessageDto;
import com.ansh.tai.domain.entity.ChatMessage;
import com.ansh.tai.domain.entity.Conversation;
import com.ansh.tai.mapper.ChatMapper;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ChatMapperImpl implements ChatMapper {
    @Override
    public ConversationDto toDto(Conversation c) {
        return new ConversationDto(c.getId(), c.getCourse().getId(), c.getTitle(), c.getCreatedAt(), c.getUpdatedAt());
    }

    @Override
    public MessageDto toDto(ChatMessage m) {
        return new MessageDto(m.getId(), m.getConversation().getId(), m.getRole(), m.getContent(),
                m.getDocumentIds() == null ? List.of() : m.getDocumentIds(), m.getCreatedAt(), m.getSources() == null ? List.of() : m.getSources());
    }
}