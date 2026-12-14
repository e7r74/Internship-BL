package com.bitlab.internship.service;


import com.bitlab.internship.dto.LessonDto;
import com.bitlab.internship.model.Lesson;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface LessonService {
    Page<LessonDto> getAllLessons(Pageable pageable);
    LessonDto getByIdLesson(Long id);
    List<LessonDto> getLessonByChapterId(Long chapterId);
    LessonDto updateLesson(Long id, LessonDto lessonDto);
    LessonDto createLesson(LessonDto lessonDto);
    boolean deleteLesson(Long id);
}
