package com.ansh.tai.domain;

import jakarta.persistence.Embeddable;

import java.util.UUID;

@Embeddable
public record MessageSource(UUID documentId, String fileName, int pageNumber) {
}
