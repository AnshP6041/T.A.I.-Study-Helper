package com.ansh.tai.domain;

import java.util.UUID;

public record ChunkHit(UUID documentId,
                       String fileName,
                       int pageNumber,
                       int chunkIndex,
                       String content,
                       double similarity) {
}
