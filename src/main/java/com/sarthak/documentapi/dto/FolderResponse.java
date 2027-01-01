package com.sarthak.documentapi.dto;

import java.time.LocalDateTime;

public record FolderResponse(
        Long id,
        String name,
        long documentCount,
        LocalDateTime createdAt
) {
}