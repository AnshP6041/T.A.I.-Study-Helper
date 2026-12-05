package com.ansh.tai.processing;

import com.ansh.tai.domain.entity.ChatTurn;

import java.util.List;

public interface ChatModelService {
    String complete(String system, List<ChatTurn> messages, int maxTokens);
}
