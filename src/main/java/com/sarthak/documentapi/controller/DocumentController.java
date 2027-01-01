
package com.sarthak.documentapi.controller;

import com.sarthak.documentapi.dto.DocumentResponse;
import com.sarthak.documentapi.service.DocumentService;
import com.sarthak.documentapi.service.FolderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.sarthak.documentapi.dto.MoveDocumentRequest;
import java.util.List;
import com.sarthak.documentapi.dto.DocumentDownload;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.nio.charset.StandardCharsets;



@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    @PatchMapping("/{id}/folder")
    public ResponseEntity<DocumentResponse> moveDocument(
            @PathVariable Long id,
            @RequestBody MoveDocumentRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                folderService.moveDocument(
                        authentication.getName(), id, request
                )
        );
    }

    private final DocumentService documentService;
    private final FolderService folderService;

    public DocumentController(
            DocumentService documentService,
            FolderService folderService
    ) {
        this.documentService = documentService;
        this.folderService = folderService;
    }

    @PostMapping("/upload")
    public ResponseEntity<DocumentResponse> upload(
            @RequestParam("file") MultipartFile file,
            Authentication authentication
    ) {
        DocumentResponse response = documentService.upload(
                authentication.getName(), file
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<DocumentResponse>> listDocuments(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                documentService.listDocuments(authentication.getName())
        );
    }


    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> downloadDocument(
            @PathVariable Long id,
            Authentication authentication
    ) {
        DocumentDownload download = documentService.downloadDocument(
                authentication.getName(), id
        );

        MediaType contentType;

        try {
            contentType = MediaType.parseMediaType(download.contentType());
        } catch (RuntimeException exception) {
            contentType = MediaType.APPLICATION_OCTET_STREAM;
        }

        return ResponseEntity.ok()
                .contentType(contentType)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(
                                        download.fileName(),
                                        StandardCharsets.UTF_8
                                )
                                .build()
                                .toString()
                )
                .body(download.resource());
    }



    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable Long id,
            Authentication authentication
    ) {
        documentService.deleteDocument(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
