package com.ansh.tai.exception;

import java.util.UUID;

public class ConversationNotFoundException extends RuntimeException {
    public ConversationNotFoundException(UUID id) {
        super(String.format("Conversation with ID '%s' does not exist.", id));
    }
}
