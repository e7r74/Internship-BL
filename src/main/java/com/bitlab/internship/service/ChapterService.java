package com.bitlab.internship.service;


import com.bitlab.internship.dto.ChapterDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ChapterService {
    Page<ChapterDto> getAllChapters(Pageable pageable);
    ChapterDto getByIdChapter(Long id);
    List<ChapterDto> getChapterByCourseId(Long courseId);
    ChapterDto updateChapter(Long id, ChapterDto chapterDto);
    ChapterDto createChapter(ChapterDto chapterDto);
    boolean deleteChapter(Long id);
}
