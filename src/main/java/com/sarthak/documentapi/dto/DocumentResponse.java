package com.sarthak.documentapi.dto;

import java.time.LocalDateTime;

public record DocumentResponse(
        Long id,
        String fileName,
        String contentType,
        Long fileSize,
        LocalDateTime uploadedAt,
        Long folderId,
        String folderName
) {
    // Retains compatibility with existing code using five arguments.
    public DocumentResponse(
            Long id,
            String fileName,
            String contentType,
            Long fileSize,
            LocalDateTime uploadedAt
    ) {
        this(id, fileName, contentType, fileSize, uploadedAt, null, null);
    }
}