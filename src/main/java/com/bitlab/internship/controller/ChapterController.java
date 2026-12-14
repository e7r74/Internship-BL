package com.bitlab.internship.controller;

import com.bitlab.internship.dto.ChapterDto;
import com.bitlab.internship.service.ChapterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/chapters")
@Tag(name = "Chapter controller", description = "Course chapters management APIs")
public class ChapterController {
    private final ChapterService chapterService;

    @GetMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    @Operation(summary = "Get all chapters", description = "Retrieves a list of all course chapters")
    public ResponseEntity<Page<ChapterDto>> getAllChapters(
            @PageableDefault(size = 10, sort = "id")Pageable pageable){
        Page<ChapterDto> chapterDtos= chapterService.getAllChapters(pageable);
        return ResponseEntity.ok(chapterDtos);
    }
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    @Operation(summary = "Get chapter by id", description = "Retrieves a specific chapter by its unique identifier")
    public ResponseEntity<ChapterDto> getByIdChapter(@PathVariable Long id){
        ChapterDto chapterDto= chapterService.getByIdChapter(id);
        return ResponseEntity.ok(chapterDto);
    }
    @GetMapping("/course/{courseId}")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    @Operation(summary = "Get chapters by course ID", description = "Retrieves a list of all chapters belonging to a specific course")
    public ResponseEntity<List<ChapterDto>> getChapterByCourseId(@PathVariable Long courseId){
        List<ChapterDto> chapterDtos=chapterService.getChapterByCourseId(courseId);
        return ResponseEntity.ok(chapterDtos);
    }
    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a new chapter", description = "Adds a new chapter record to the database")
    public ResponseEntity<ChapterDto> createChapter(@Valid @RequestBody ChapterDto chapterDto){
        ChapterDto createChapter= chapterService.createChapter(chapterDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(createChapter);
    }

    @PutMapping("/update/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update chapter", description = "Updates an existing chapter by its ID")
    public ResponseEntity<ChapterDto> updateChapter(@PathVariable Long id,
                                                    @Valid @RequestBody ChapterDto chapterDto){
        ChapterDto updChapter= chapterService.updateChapter(id,chapterDto);
        return ResponseEntity.ok(updChapter);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete chapter", description = "Removes a chapter from the database by its ID")
    public ResponseEntity<Boolean> deleteChapter(@PathVariable Long id){
        Boolean chapterDto= chapterService.deleteChapter(id);
        return ResponseEntity.ok(chapterDto);
    }

}
