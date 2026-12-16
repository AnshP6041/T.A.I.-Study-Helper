package com.ansh.tai.domain;

import java.util.UUID;

public record SendMessageRequest(String content, UUID documentId, Integer pageNumber) {
}
