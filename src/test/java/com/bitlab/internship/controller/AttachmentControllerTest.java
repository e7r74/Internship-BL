package com.bitlab.internship.controller;

import com.bitlab.internship.config.SecurityConfig;
import com.bitlab.internship.dto.AttachmentDto;
import com.bitlab.internship.service.AttachmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AttachmentController.class)
@Import(SecurityConfig.class)
class AttachmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AttachmentService attachmentService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    @WithMockUser(roles = "TEACHER")
    void uploadFile_AsTeacher_ReturnsCreated() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "notes.pdf", MediaType.APPLICATION_PDF_VALUE, "PDF".getBytes(StandardCharsets.UTF_8)
        );
        AttachmentDto dto = AttachmentDto.builder()
                .id(1L)
                .name("notes.pdf")
                .url("uuid_notes.pdf")
                .lessonId(3L)
                .build();

        when(attachmentService.uploadAttachment(eq(3L), any())).thenReturn(dto);

        mockMvc.perform(multipart("/api/attachments/upload")
                        .file(file)
                        .param("lessonId", "3"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("notes.pdf"))
                .andExpect(jsonPath("$.lessonId").value(3));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void uploadFile_AsAdmin_ReturnsCreated() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "slides.pdf", MediaType.APPLICATION_PDF_VALUE, "PDF".getBytes(StandardCharsets.UTF_8)
        );
        AttachmentDto dto = AttachmentDto.builder()
                .id(2L)
                .name("slides.pdf")
                .url("uuid_slides.pdf")
                .lessonId(3L)
                .build();

        when(attachmentService.uploadAttachment(eq(3L), any())).thenReturn(dto);

        mockMvc.perform(multipart("/api/attachments/upload")
                        .file(file)
                        .param("lessonId", "3"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(2));
    }

    @Test
    @WithMockUser(roles = "USER")
    void uploadFile_AsUser_ReturnsForbidden() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "hack.pdf", MediaType.APPLICATION_PDF_VALUE, "PDF".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/attachments/upload")
                        .file(file)
                        .param("lessonId", "3"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "USER")
    void downloadFile_AsUser_ReturnsFileStream() throws Exception {
        AttachmentDto meta = AttachmentDto.builder()
                .id(1L)
                .name("lecture.pdf")
                .url("uuid_lecture.pdf")
                .lessonId(3L)
                .build();
        InputStreamResource resource = new InputStreamResource(
                new ByteArrayInputStream("file-content".getBytes(StandardCharsets.UTF_8))
        );

        when(attachmentService.getAttachmentById(1L)).thenReturn(meta);
        when(attachmentService.downloadAttachment(eq(1L), any())).thenReturn(resource);

        mockMvc.perform(get("/api/attachments/download/1"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''lecture.pdf"))
                .andExpect(content().string("file-content"));
    }

    @Test
    void downloadFile_Unauthenticated_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/attachments/download/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void getAttachmentsByLessonId_AsUser_ReturnsList() throws Exception {
        AttachmentDto dto = AttachmentDto.builder()
                .id(1L)
                .name("lecture.pdf")
                .url("uuid_lecture.pdf")
                .lessonId(3L)
                .build();

        when(attachmentService.getAttachmentByLessonId(3L)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/attachments/lesson/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("lecture.pdf"));
    }
}