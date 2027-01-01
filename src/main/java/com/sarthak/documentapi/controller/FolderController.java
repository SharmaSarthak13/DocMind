package com.sarthak.documentapi.controller;

import com.sarthak.documentapi.dto.CreateFolderRequest;
import com.sarthak.documentapi.dto.FolderResponse;
import com.sarthak.documentapi.service.FolderService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/folders")
public class FolderController {

    private final FolderService folderService;

    public FolderController(FolderService folderService) {
        this.folderService = folderService;
    }

    @PostMapping
    public ResponseEntity<FolderResponse> createFolder(
            @RequestBody CreateFolderRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                folderService.createFolder(authentication.getName(), request)
        );
    }

    @GetMapping
    public ResponseEntity<List<FolderResponse>> listFolders(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                folderService.listFolders(authentication.getName())
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<FolderResponse> renameFolder(
            @PathVariable Long id,
            @RequestBody CreateFolderRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                folderService.renameFolder(
                        authentication.getName(), id, request
                )
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFolder(
            @PathVariable Long id,
            Authentication authentication
    ) {
        folderService.deleteFolder(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}