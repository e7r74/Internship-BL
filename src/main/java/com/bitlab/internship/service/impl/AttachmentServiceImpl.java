package com.bitlab.internship.service.impl;

import com.bitlab.internship.dto.AttachmentDto;
import com.bitlab.internship.mappers.AttachmentMapper;
import com.bitlab.internship.model.Attachment;
import com.bitlab.internship.model.Lesson;
import com.bitlab.internship.repository.AttachmentRepository;
import com.bitlab.internship.repository.LessonRepository;
import com.bitlab.internship.service.AttachmentService;
import com.bitlab.internship.service.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class AttachmentServiceImpl implements AttachmentService {

    private final AttachmentRepository attachmentRepository;
    private final LessonRepository lessonRepository;
    private final FileService fileService;
    private final AttachmentMapper attachmentMapper;

    @Override
    @Transactional
    public AttachmentDto uploadAttachment(Long lessonId, MultipartFile file) {
        log.info("Uploading attachment for lessonId: {}", lessonId);

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new IllegalArgumentException("Lesson not found with id: " + lessonId));

        String storedFileName = fileService.uploadFile(file);
        String originalFileName = (file.getOriginalFilename() != null && !file.getOriginalFilename().isBlank())
                ? file.getOriginalFilename()
                : storedFileName;

        Attachment attachment = Attachment.builder()
                .name(originalFileName)
                .url(storedFileName)
                .lesson(lesson)
                .build();

        Attachment saved = attachmentRepository.save(attachment);
        log.info("Attachment saved with id: {} and url: {}", saved.getId(), saved.getUrl());
        return attachmentMapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public InputStreamResource downloadAttachment(Long attachmentId, Authentication authentication) {
        log.info("Downloading attachment with id: {}", attachmentId);

        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new IllegalArgumentException("Attachment not found with id: " + attachmentId));

        validateCourseAccess(attachment, authentication);

        return fileService.downloadFile(attachment.getUrl());
    }

    @Override
    @Transactional(readOnly = true)
    public AttachmentDto getAttachmentById(Long attachmentId) {
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new IllegalArgumentException("Attachment not found with id: " + attachmentId));
        return attachmentMapper.toDto(attachment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttachmentDto> getAttachmentByLessonId(Long lessonId) {
        if (!lessonRepository.existsById(lessonId)) {
            throw new IllegalArgumentException("Lesson not found with id: " + lessonId);
        }
        return attachmentMapper.toDtoList(attachmentRepository.findAllByLessonId(lessonId));
    }

    private void validateCourseAccess(Attachment attachment, Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required to download attachments");
        }
        if (attachment.getLesson() == null
                || attachment.getLesson().getChapter() == null
                || attachment.getLesson().getChapter().getCourse() == null) {
            throw new IllegalStateException("Attachment is not linked to a valid course");
        }

        boolean hasAccessRole = authentication.getAuthorities().stream()
                .anyMatch(auth ->
                        "ROLE_ADMIN".equals(auth.getAuthority()) ||
                                "ROLE_TEACHER".equals(auth.getAuthority()) ||
                                "ROLE_USER".equals(auth.getAuthority())
                );

        if (!hasAccessRole) {
            throw new AccessDeniedException("You do not have access to this course");
        }
    }
}