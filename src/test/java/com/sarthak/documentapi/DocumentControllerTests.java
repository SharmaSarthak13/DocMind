
package com.sarthak.documentapi;

import com.sarthak.documentapi.entity.Document;
import com.sarthak.documentapi.repository.DocumentRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DocumentControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DocumentRepository documentRepository;



    private String uniqueEmail() {
        return "document-" + UUID.randomUUID() + "@docmind.com";
    }

    private String registerAndLogin() throws Exception {

        String email = uniqueEmail();
        String password = "StrongPass123";

        String registerBody = """
                {
                    "name": "Document Test User",
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(email, password);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated());

        String loginBody = """
                {
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(email, password);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();

        return JsonPath.parse(responseBody).read("$.token", String.class);
    }

    private Long uploadTextFile(String token, String fileName)
            throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                fileName,
                "text/plain",
                "This is a DocMind automated test document."
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        MvcResult result = mockMvc.perform(
                        multipart("/api/documents/upload")
                                .file(file)
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fileName").value(fileName))
                .andExpect(jsonPath("$.contentType").value("text/plain"))
                .andExpect(jsonPath("$.fileSize").isNumber())
                .andExpect(jsonPath("$.uploadedAt").isNotEmpty())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();

        return JsonPath.parse(responseBody).read("$.id", Long.class);
    }

    @Test
    void uploadValidTextFileSuccessfully() throws Exception {

        String token = registerAndLogin();

        Long documentId = uploadTextFile(token, "test-document.txt");

        Document document = documentRepository.findById(documentId)
                .orElseThrow();

        assertEquals("test-document.txt", document.getFileName());
        assertTrue(Files.exists(Path.of(document.getStoragePath())));
    }

    @Test
    void uploadInvalidPdfReturnsBadRequest() throws Exception {

        String token = registerAndLogin();
        long documentsBefore = documentRepository.count();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "invalid.pdf",
                "application/pdf",
                "This is not a valid PDF file."
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        mockMvc.perform(
                        multipart("/api/documents/upload")
                                .file(file)
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isBadRequest());

        assertEquals(documentsBefore, documentRepository.count());
    }

    @Test
    void listDocumentsReturnsOnlyAuthenticatedUsersDocuments()
            throws Exception {

        String tokenA = registerAndLogin();
        String tokenB = registerAndLogin();

        uploadTextFile(tokenA, "user-a-document.txt");
        uploadTextFile(tokenB, "user-b-document.txt");

        mockMvc.perform(get("/api/documents")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].fileName")
                        .value("user-a-document.txt"));

        mockMvc.perform(get("/api/documents")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].fileName")
                        .value("user-b-document.txt"));
    }

    @Test
    void deleteOwnDocumentSuccessfully() throws Exception {

        String token = registerAndLogin();

        Long documentId = uploadTextFile(token, "delete-test.txt");

        Document document = documentRepository.findById(documentId)
                .orElseThrow();

        Path storedFile = Path.of(document.getStoragePath());

        assertTrue(Files.exists(storedFile));

        mockMvc.perform(delete("/api/documents/" + documentId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        assertFalse(documentRepository.existsById(documentId));
        assertFalse(Files.exists(storedFile));
    }

    @Test
    void userCannotDeleteAnotherUsersDocument() throws Exception {

        String tokenA = registerAndLogin();
        String tokenB = registerAndLogin();

        Long documentId = uploadTextFile(tokenA, "owner-document.txt");

        Document document = documentRepository.findById(documentId)
                .orElseThrow();

        Path storedFile = Path.of(document.getStoragePath());

        mockMvc.perform(delete("/api/documents/" + documentId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        assertTrue(documentRepository.existsById(documentId));
        assertTrue(Files.exists(storedFile));
    }
}
