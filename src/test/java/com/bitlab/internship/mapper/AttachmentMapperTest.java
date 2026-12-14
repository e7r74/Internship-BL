package com.bitlab.internship.mapper;

import com.bitlab.internship.dto.AttachmentDto;
import com.bitlab.internship.mappers.AttachmentMapper;
import com.bitlab.internship.model.Attachment;
import com.bitlab.internship.model.Lesson;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AttachmentMapperTest {

    private final AttachmentMapper attachmentMapper = Mappers.getMapper(AttachmentMapper.class);

    @Test
    void toDto_ValidAttachment_MapsAllFieldsIncludingLessonId() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 14, 21, 45);
        Lesson lesson = Lesson.builder().id(3L).name("Lecture").build();

        Attachment attachment = Attachment.builder()
                .id(1L)
                .name("lecture.pdf")
                .url("uuid_lecture.pdf")
                .lesson(lesson)
                .createdTime(now)
                .build();

        AttachmentDto dto = attachmentMapper.toDto(attachment);

        assertNotNull(dto);
        assertEquals(1L, dto.getId());
        assertEquals("lecture.pdf", dto.getName());
        assertEquals("uuid_lecture.pdf", dto.getUrl());
        assertEquals(3L, dto.getLessonId());
        assertEquals(now, dto.getCreatedTime());
    }

    @Test
    void toDto_NullAttachment_ReturnsNull() {
        assertNull(attachmentMapper.toDto(null));
    }

    @Test
    void toDto_AttachmentWithNullLesson_SetsLessonIdToNull() {
        Attachment attachment = Attachment.builder()
                .id(2L)
                .name("orphan.pdf")
                .url("uuid_orphan.pdf")
                .lesson(null)
                .build();

        AttachmentDto dto = attachmentMapper.toDto(attachment);

        assertNotNull(dto);
        assertEquals(2L, dto.getId());
        assertNull(dto.getLessonId());
    }

    @Test
    void toDtoList_ValidList_MapsAllElements() {
        Lesson lesson = Lesson.builder().id(3L).build();
        Attachment first = Attachment.builder()
                .id(1L)
                .name("file1.pdf")
                .url("uuid_file1.pdf")
                .lesson(lesson)
                .build();
        Attachment second = Attachment.builder()
                .id(2L)
                .name("file2.pdf")
                .url("uuid_file2.pdf")
                .lesson(lesson)
                .build();

        List<AttachmentDto> result = attachmentMapper.toDtoList(List.of(first, second));

        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("file1.pdf", result.get(0).getName());
        assertEquals(3L, result.get(0).getLessonId());
        assertEquals("file2.pdf", result.get(1).getName());
        assertEquals(3L, result.get(1).getLessonId());
    }

    @Test
    void toDtoList_EmptyAndNullList_HandlesGracefully() {
        assertNull(attachmentMapper.toDtoList(null));
        assertTrue(attachmentMapper.toDtoList(Collections.emptyList()).isEmpty());
    }
}