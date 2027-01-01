package com.sarthak.documentapi.service;

import com.sarthak.documentapi.dto.CreateFolderRequest;
import com.sarthak.documentapi.dto.FolderResponse;
import com.sarthak.documentapi.dto.DocumentResponse;
import com.sarthak.documentapi.dto.MoveDocumentRequest;
import com.sarthak.documentapi.entity.Document;
import com.sarthak.documentapi.entity.Folder;
import com.sarthak.documentapi.entity.User;
import com.sarthak.documentapi.repository.DocumentRepository;
import com.sarthak.documentapi.repository.FolderRepository;
import com.sarthak.documentapi.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class FolderService {

    private final FolderRepository folderRepository;
    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;

    public FolderService(
            FolderRepository folderRepository,
            DocumentRepository documentRepository,
            UserRepository userRepository
    ) {
        this.folderRepository = folderRepository;
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"
                ));
    }

    private Folder getFolder(Long folderId, Long userId) {
        return folderRepository.findByIdAndUser_Id(folderId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Folder not found"
                ));
    }

    private String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Folder name is required"
            );
        }

        String cleaned = name.trim();

        if (cleaned.length() > 50) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Folder name cannot exceed 50 characters"
            );
        }

        return cleaned;
    }

    private void checkDuplicateName(
            String name, Long userId, Long excludedFolderId
    ) {
        folderRepository.findByNameIgnoreCaseAndUser_Id(name, userId)
                .ifPresent(existing -> {
                    if (!existing.getId().equals(excludedFolderId)) {
                        throw new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "A folder with this name already exists"
                        );
                    }
                });
    }

    @Transactional
    public FolderResponse createFolder(
            String email, CreateFolderRequest request
    ) {
        User user = getUser(email);
        String name = validateName(request.name());

        checkDuplicateName(name, user.getId(), null);

        Folder folder = new Folder();
        folder.setName(name);
        folder.setUser(user);

        return toResponse(folderRepository.save(folder), 0);
    }

    @Transactional(readOnly = true)
    public List<FolderResponse> listFolders(String email) {
        User user = getUser(email);

        return folderRepository
                .findAllByUser_IdOrderByNameAsc(user.getId())
                .stream()
                .map(folder -> toResponse(
                        folder,
                        documentRepository.countByFolder_IdAndUser_Id(
                                folder.getId(), user.getId()
                        )
                ))
                .toList();
    }

    @Transactional
    public FolderResponse renameFolder(
            String email, Long folderId, CreateFolderRequest request
    ) {
        User user = getUser(email);
        Folder folder = getFolder(folderId, user.getId());

        String name = validateName(request.name());
        checkDuplicateName(name, user.getId(), folderId);

        folder.setName(name);

        return toResponse(
                folderRepository.save(folder),
                documentRepository.countByFolder_IdAndUser_Id(
                        folderId, user.getId()
                )
        );
    }

    @Transactional
    public void deleteFolder(String email, Long folderId) {
        User user = getUser(email);
        Folder folder = getFolder(folderId, user.getId());

        List<Document> documents =
                documentRepository.findAllByFolder_IdAndUser_Id(
                        folderId, user.getId()
                );

        // Keep documents and their physical files; only remove the folder link.
        for (Document document : documents) {
            document.setFolder(null);
        }

        documentRepository.saveAll(documents);
        folderRepository.delete(folder);
    }

    @Transactional
    public DocumentResponse moveDocument(
            String email,
            Long documentId,
            MoveDocumentRequest request
    ) {
        User user = getUser(email);

        Document document = documentRepository
                .findByIdAndUser_Id(documentId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Document not found"
                ));

        Folder folder = null;

        if (request.folderId() != null) {
            folder = getFolder(request.folderId(), user.getId());
        }

        document.setFolder(folder);

        return toDocumentResponse(documentRepository.save(document));
    }

    private FolderResponse toResponse(Folder folder, long count) {
        return new FolderResponse(
                folder.getId(),
                folder.getName(),
                count,
                folder.getCreatedAt()
        );
    }

    private DocumentResponse toDocumentResponse(Document document) {
        Folder folder = document.getFolder();

        return new DocumentResponse(
                document.getId(),
                document.getFileName(),
                document.getContentType(),
                document.getFileSize(),
                document.getUploadedAt(),
                folder == null ? null : folder.getId(),
                folder == null ? null : folder.getName()
        );
    }
}