package com.ansh.tai.domain;

import com.ansh.tai.domain.dto.MessageDto;

public record SendMessageResponse(MessageDto userMessage,
                                  MessageDto assistantMessage) {
}
