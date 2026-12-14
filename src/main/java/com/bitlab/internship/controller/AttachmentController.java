package com.bitlab.internship.controller;

import com.bitlab.internship.dto.AttachmentDto;
import com.bitlab.internship.service.AttachmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/attachments")
@Tag(name = "Attachment Controller", description = "Lesson attachments upload and download APIs")
public class AttachmentController {

    private final AttachmentService attachmentService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Operation(summary = "Upload file to lesson", description = "Uploads a file to MinIO and attaches it to a lesson")
    public ResponseEntity<AttachmentDto> uploadFile(
            @RequestParam("lessonId") Long lessonId,
            @RequestPart("file") MultipartFile file) {
        AttachmentDto created = attachmentService.uploadAttachment(lessonId, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/download/{id}")
    @PreAuthorize("hasAnyRole('USER', 'TEACHER', 'ADMIN')")
    @Operation(summary = "Download attachment", description = "Downloads an attachment file after checking course access")
    public ResponseEntity<InputStreamResource> downloadFile(
            @PathVariable Long id,
            Authentication authentication) {
        AttachmentDto meta = attachmentService.getAttachmentById(id);
        InputStreamResource resource = attachmentService.downloadAttachment(id, authentication);

        String encodedName = URLEncoder.encode(meta.getName(), StandardCharsets.UTF_8)
                .replace("+", "%20");

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedName)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }

    @GetMapping("/lesson/{lessonId}")
    @PreAuthorize("hasAnyRole('USER', 'TEACHER', 'ADMIN')")
    @Operation(summary = "Get lesson attachments", description = "Retrieves all attachments linked to a specific lesson")
    public ResponseEntity<List<AttachmentDto>> getAttachmentsByLessonId(@PathVariable Long lessonId) {
        return ResponseEntity.ok(attachmentService.getAttachmentByLessonId(lessonId));
    }
}