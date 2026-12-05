package com.ansh.tai.domain.dto;

import com.ansh.tai.domain.MessageSource;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MessageDto(UUID id,
                         UUID conversationId,
                         String role,
                         String content,
                         List<UUID> documentIds,
                         Instant createdAt,
                         List<MessageSource> sources) {
}
