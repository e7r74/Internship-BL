package com.bitlab.internship.service;

import com.bitlab.internship.dto.AttachmentDto;
import com.bitlab.internship.mappers.AttachmentMapper;
import com.bitlab.internship.model.Attachment;
import com.bitlab.internship.model.Chapter;
import com.bitlab.internship.model.Course;
import com.bitlab.internship.model.Lesson;
import com.bitlab.internship.repository.AttachmentRepository;
import com.bitlab.internship.repository.LessonRepository;
import com.bitlab.internship.service.impl.AttachmentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.InputStreamResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceImplTest {

    @Mock
    private AttachmentRepository attachmentRepository;

    @Mock
    private LessonRepository lessonRepository;

    @Mock
    private FileService fileService;

    @Mock
    private AttachmentMapper attachmentMapper;

    @InjectMocks
    private AttachmentServiceImpl attachmentService;

    private Course course;
    private Chapter chapter;
    private Lesson lesson;
    private Attachment attachment;
    private AttachmentDto attachmentDto;

    @BeforeEach
    void setUp() {
        course = Course.builder().id(1L).name("Java Developer").build();
        chapter = Chapter.builder().id(1L).name("If-else").course(course).build();
        lesson = Lesson.builder().id(3L).name("Lecture").chapter(chapter).build();

        attachment = Attachment.builder()
                .id(1L)
                .name("lecture.pdf")
                .url("uuid_lecture.pdf")
                .lesson(lesson)
                .build();

        attachmentDto = AttachmentDto.builder()
                .id(1L)
                .name("lecture.pdf")
                .url("uuid_lecture.pdf")
                .lessonId(3L)
                .build();
    }

    @Test
    void uploadAttachment_Success_ReturnsDto() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "lecture.pdf", "application/pdf", "content".getBytes(StandardCharsets.UTF_8)
        );

        when(lessonRepository.findById(3L)).thenReturn(Optional.of(lesson));
        when(fileService.uploadFile(file)).thenReturn("uuid_lecture.pdf");
        when(attachmentRepository.save(any(Attachment.class))).thenReturn(attachment);
        when(attachmentMapper.toDto(attachment)).thenReturn(attachmentDto);

        AttachmentDto result = attachmentService.uploadAttachment(3L, file);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("lecture.pdf", result.getName());
        assertEquals("uuid_lecture.pdf", result.getUrl());
        verify(fileService, times(1)).uploadFile(file);
        verify(attachmentRepository, times(1)).save(any(Attachment.class));
    }

    @Test
    void uploadAttachment_LessonNotFound_ThrowsException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "lecture.pdf", "application/pdf", "content".getBytes(StandardCharsets.UTF_8)
        );

        when(lessonRepository.findById(99L)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> attachmentService.uploadAttachment(99L, file)
        );

        assertEquals("Lesson not found with id: 99", ex.getMessage());
        verify(fileService, never()).uploadFile(any());
        verify(attachmentRepository, never()).save(any());
    }

    @Test
    void downloadAttachment_AuthorizedUser_ReturnsResource() {
        Authentication auth = new UsernamePasswordAuthenticationToken(
                "student", "pass", List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        InputStreamResource mockResource = new InputStreamResource(new ByteArrayInputStream("data".getBytes()));

        when(attachmentRepository.findById(1L)).thenReturn(Optional.of(attachment));
        when(fileService.downloadFile("uuid_lecture.pdf")).thenReturn(mockResource);

        InputStreamResource result = attachmentService.downloadAttachment(1L, auth);

        assertNotNull(result);
        assertEquals(mockResource, result);
        verify(fileService, times(1)).downloadFile("uuid_lecture.pdf");
    }

    @Test
    void downloadAttachment_Unauthenticated_ThrowsAccessDeniedException() {
        when(attachmentRepository.findById(1L)).thenReturn(Optional.of(attachment));

        assertThrows(
                AccessDeniedException.class,
                () -> attachmentService.downloadAttachment(1L, null)
        );

        verify(fileService, never()).downloadFile(any());
    }

    @Test
    void downloadAttachment_MissingRole_ThrowsAccessDeniedException() {
        Authentication auth = new UsernamePasswordAuthenticationToken(
                "guest", "pass", List.of(new SimpleGrantedAuthority("ROLE_GUEST"))
        );
        when(attachmentRepository.findById(1L)).thenReturn(Optional.of(attachment));

        assertThrows(
                AccessDeniedException.class,
                () -> attachmentService.downloadAttachment(1L, auth)
        );

        verify(fileService, never()).downloadFile(any());
    }

    @Test
    void downloadAttachment_NotFound_ThrowsException() {
        Authentication auth = new UsernamePasswordAuthenticationToken(
                "user", "pass", List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        when(attachmentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> attachmentService.downloadAttachment(99L, auth)
        );
    }

    @Test
    void getAttachmentsByLessonId_Success_ReturnsList() {
        when(lessonRepository.existsById(3L)).thenReturn(true);
        when(attachmentRepository.findAllByLessonId(3L)).thenReturn(List.of(attachment));
        when(attachmentMapper.toDtoList(List.of(attachment))).thenReturn(List.of(attachmentDto));

        List<AttachmentDto> result = attachmentService.getAttachmentByLessonId(3L);

        assertEquals(1, result.size());
        assertEquals("lecture.pdf", result.get(0).getName());
    }
}