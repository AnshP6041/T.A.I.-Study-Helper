package com.ansh.tai.domain.dto;

import java.time.Instant;
import java.util.UUID;

public record ConversationDto(UUID id,
                              UUID courseId,
                              String title,
                              Instant createdAt,
                              Instant updatedAt) {
}
