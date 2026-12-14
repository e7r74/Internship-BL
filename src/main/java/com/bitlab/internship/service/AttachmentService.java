package com.bitlab.internship.service;

import com.bitlab.internship.dto.AttachmentDto;
import org.springframework.core.io.InputStreamResource;
import org.springframework.security.core.Authentication;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.List;

public interface AttachmentService {
    AttachmentDto uploadAttachment(Long lessonId, MultipartFile multipartFile);
    InputStreamResource downloadAttachment(Long attachmentId, Authentication authentication);
    AttachmentDto getAttachmentById(Long attachmentId);
    List<AttachmentDto> getAttachmentByLessonId(Long lessonId);
}
