
package com.sarthak.documentapi.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.file.InvalidPathException;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.sarthak.documentapi.dto.DocumentResponse;
import com.sarthak.documentapi.entity.Document;
import com.sarthak.documentapi.entity.User;
import com.sarthak.documentapi.repository.DocumentRepository;
import com.sarthak.documentapi.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import com.sarthak.documentapi.dto.DocumentDownload;


@Service
public class DocumentService {


    private static final Logger logger =
            LoggerFactory.getLogger(DocumentService.class);
    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final Path storageDirectory;

    public DocumentService(
            DocumentRepository documentRepository,
            UserRepository userRepository,
            @Value("${app.storage.location:uploads}") String storageLocation
    ) {
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
        this.storageDirectory = Paths.get(storageLocation)
                .toAbsolutePath()
                .normalize();
    }

    private Path resolveStoredPath(String storedPath) {

        if (storedPath == null || storedPath.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Invalid stored file path"
            );
        }

        try {
            Path filePath = Paths.get(storedPath)
                    .toAbsolutePath()
                    .normalize();

            if (!filePath.startsWith(storageDirectory)
                    || filePath.equals(storageDirectory)) {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Stored file path is outside the storage directory"
                );
            }

            return filePath;

        } catch (InvalidPathException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Invalid stored file path"
            );
        }
    }

    private void deleteFileQuietly(Path filePath, String operation) {

        try {
            Files.deleteIfExists(filePath);

        } catch (IOException | RuntimeException exception) {

            logger.error(
                    "Could not delete file during {}: {}",
                    operation,
                    filePath,
                    exception
            );
        }
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"
                ));
    }

    private void validateFile(MultipartFile file) {

        String originalName = file.getOriginalFilename();

        if (originalName == null || originalName.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid filename"
            );
        }

        int dot = originalName.lastIndexOf('.');

        if (dot <= 0 || dot == originalName.length() - 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File must have a valid extension"
            );
        }

        String extension = originalName.substring(dot + 1).toLowerCase();

        try {
            switch (extension) {
                case "pdf" -> validatePdf(file);
                case "txt" -> validateTxt(file);
                case "docx" -> validateDocx(file);
                default -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Only PDF, TXT and DOCX files are allowed"
                );
            }

        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid or corrupted file"
            );
        }
    }


    private void validatePdf(MultipartFile file) throws IOException {

        try (InputStream input = file.getInputStream()) {

            byte[] header = input.readNBytes(1024);

            byte[] signature = "%PDF-".getBytes(StandardCharsets.US_ASCII);

            boolean valid = false;

            for (int i = 0; i <= header.length - signature.length; i++) {

                boolean matches = true;

                for (int j = 0; j < signature.length; j++) {
                    if (header[i + j] != signature[j]) {
                        matches = false;
                        break;
                    }
                }

                if (matches) {
                    valid = true;
                    break;
                }
            }

            if (!valid) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid PDF file"
                );
            }
        }
    }


    private void validateTxt(MultipartFile file) throws IOException {

        byte[] content = file.getBytes();

        if (content.length == 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Text file cannot be empty"
            );
        }

        // Reject null bytes, which are generally unexpected in plain text.
        for (byte b : content) {
            if (b == 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid text file"
                );
            }
        }

        try {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content));

        } catch (java.nio.charset.CharacterCodingException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Text file must contain valid UTF-8 content"
            );
        }
    }

    private void validateDocx(MultipartFile file) throws IOException {

        Set<String> requiredEntries = Set.of(
                "[Content_Types].xml",
                "_rels/.rels",
                "word/document.xml"
        );

        Set<String> foundEntries = new HashSet<>();

        long totalUncompressedSize = 0;
        int entryCount = 0;

        final long MAX_UNCOMPRESSED_SIZE = 50L * 1024 * 1024;
        final int MAX_ENTRIES = 1000;

        try (ZipInputStream zip = new ZipInputStream(file.getInputStream())) {

            ZipEntry entry;

            while ((entry = zip.getNextEntry()) != null) {

                entryCount++;

                if (entryCount > MAX_ENTRIES) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "DOCX contains too many entries"
                    );
                }

                if (!entry.isDirectory()) {

                    foundEntries.add(entry.getName());

                    byte[] buffer = new byte[8192];
                    int bytesRead;

                    while ((bytesRead = zip.read(buffer)) != -1) {

                        totalUncompressedSize += bytesRead;

                        if (totalUncompressedSize > MAX_UNCOMPRESSED_SIZE) {
                            throw new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "DOCX file exceeds the allowed expanded size"
                            );
                        }
                    }
                }

                zip.closeEntry();
            }
        }

        if (!foundEntries.containsAll(requiredEntries)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid DOCX document structure"
            );
        }
    }

    @Transactional
    public DocumentResponse upload(String email, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Please select a non-empty file"
            );
        }
        validateFile(file);

        User user = getUser(email);

        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) {
            originalName = "uploaded-file";
        }

        // Strip any directory components from the supplied filename.
        originalName = originalName.replace('\\', '/');
        originalName = originalName.substring(
                originalName.lastIndexOf('/') + 1
        );

        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank()) {
            contentType = "application/octet-stream";
        }

        // Generate a unique disk filename; never trust the client's path.
        String diskName = UUID.randomUUID().toString();
        String extension = "";

        int dot = originalName.lastIndexOf('.');
        if (dot > 0 && dot < originalName.length() - 1) {
            extension = originalName.substring(dot);
        }
        diskName += extension;

        Path destination = storageDirectory.resolve(diskName).normalize();

        if (!destination.startsWith(storageDirectory)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid file path"
            );
        }

        try {
            Files.createDirectories(storageDirectory);
            file.transferTo(destination);

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {

                        @Override
                        public void afterCompletion(int status) {

                            if (status != STATUS_COMMITTED) {
                                deleteFileQuietly(
                                        destination,
                                        "upload transaction rollback"
                                );
                            }
                        }
                    }
            );

            Document document = new Document();
            document.setFileName(originalName);
            document.setStoragePath(destination.toString());
            document.setContentType(contentType);
            document.setFileSize(file.getSize());
            document.setUser(user);

            Document saved = documentRepository.save(document);
            return toResponse(saved);

        } catch (IOException | RuntimeException exception) {
            try {
                Files.deleteIfExists(destination);
            } catch (IOException ignored) {
                // Preserve the original failure.
            }

            if (exception instanceof ResponseStatusException responseException) {
                throw responseException;
            }

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not store the uploaded file"
            );
        }
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> listDocuments(String email) {
        User user = getUser(email);

        return documentRepository.findAllByUser_Id(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void deleteDocument(String email, Long id) {

        User user = getUser(email);

        Document document = documentRepository
                .findByIdAndUser_Id(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Document not found"
                ));

        Path filePath = resolveStoredPath(document.getStoragePath());

        documentRepository.delete(document);

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {

                        deleteFileQuietly(
                                filePath,
                                "document deletion"
                        );
                    }
                }
        );
    }
    private DocumentResponse toResponse(Document document) {
        return new DocumentResponse(
                document.getId(),
                document.getFileName(),
                document.getContentType(),
                document.getFileSize(),
                document.getUploadedAt(),
                document.getFolder() == null
                        ? null : document.getFolder().getId(),
                document.getFolder() == null
                        ? null : document.getFolder().getName()
        );
    }


    @Transactional(readOnly = true)
    public DocumentDownload downloadDocument(String email, Long id) {

        User user = getUser(email);

        Document document = documentRepository
                .findByIdAndUser_Id(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Document not found"
                ));

        Path filePath = resolveStoredPath(document.getStoragePath());

        try {
            Resource resource = new UrlResource(filePath.toUri());

            if (!resource.exists() || !resource.isReadable()) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Stored document file not found"
                );
            }

            return new DocumentDownload(
                    resource,
                    document.getFileName(),
                    document.getContentType()
            );

        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not read the document"
            );
        }
    }

}
