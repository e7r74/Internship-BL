package com.bitlab.internship.controller;

import com.bitlab.internship.dto.LessonDto;
import com.bitlab.internship.service.LessonService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.web.OAuth2ResourceServerWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = LessonController.class,
        excludeAutoConfiguration = OAuth2ResourceServerWebSecurityAutoConfiguration.class
)
@AutoConfigureMockMvc(addFilters = false)
class LessonControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private LessonService lessonService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private LessonDto lessonDto;

    @BeforeEach
    void setUp() {
        lessonDto = new LessonDto();
        lessonDto.setId(1L);
        lessonDto.setLessonName("Lecture for if-else conditions");
        lessonDto.setDescription("Theoretical foundation of logical branching.");
        lessonDto.setLessonContent("In Java, the if statement is used to evaluate a condition.");
        lessonDto.setLessonOrder(1);
        lessonDto.setChapterId(1L);
    }

    @Test
    void getAllLessonsTest() throws Exception {
        Page<LessonDto> lessonPage = new PageImpl<>(
                List.of(lessonDto),
                PageRequest.of(0, 10),
                1
        );

        Mockito.when(lessonService.getAllLessons(any(Pageable.class))).thenReturn(lessonPage);

        mockMvc.perform(get("/api/lessons"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.size()").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(1L))
                .andExpect(jsonPath("$.content[0].lessonName").value("Lecture for if-else conditions"))
                .andExpect(jsonPath("$.content[0].lessonOrder").value(1))
                .andExpect(jsonPath("$.content[0].chapterId").value(1L));

        Mockito.verify(lessonService, Mockito.times(1)).getAllLessons(any(Pageable.class));
    }

    @Test
    void getByIdLessonTest() throws Exception {
        Mockito.when(lessonService.getByIdLesson(1L)).thenReturn(lessonDto);

        mockMvc.perform(get("/api/lessons/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.lessonName").value("Lecture for if-else conditions"))
                .andExpect(jsonPath("$.lessonContent").value("In Java, the if statement is used to evaluate a condition."));

        Mockito.verify(lessonService, Mockito.times(1)).getByIdLesson(1L);
    }

    @Test
    void getLessonsByChapterIdTest() throws Exception {
        Mockito.when(lessonService.getLessonByChapterId(1L)).thenReturn(List.of(lessonDto));

        mockMvc.perform(get("/api/lessons/chapter/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size()").value(1))
                .andExpect(jsonPath("$[0].chapterId").value(1L))
                .andExpect(jsonPath("$[0].lessonName").value("Lecture for if-else conditions"));

        Mockito.verify(lessonService, Mockito.times(1)).getLessonByChapterId(1L);
    }

    @Test
    void createLessonTest() throws Exception {
        Mockito.when(lessonService.createLesson(any(LessonDto.class))).thenReturn(lessonDto);

        mockMvc.perform(post("/api/lessons/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lessonDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.lessonName").value("Lecture for if-else conditions"))
                .andExpect(jsonPath("$.lessonOrder").value(1));

        Mockito.verify(lessonService, Mockito.times(1)).createLesson(any(LessonDto.class));
    }

    @Test
    void updateLessonTest() throws Exception {
        LessonDto updatedDto = new LessonDto();
        updatedDto.setId(1L);
        updatedDto.setLessonName("Practice for if-else conditions");
        updatedDto.setDescription("Practical exercises");
        updatedDto.setLessonContent("Task 1: Write a Java program...");
        updatedDto.setLessonOrder(2);
        updatedDto.setChapterId(1L);

        Mockito.when(lessonService.updateLesson(eq(1L), any(LessonDto.class))).thenReturn(updatedDto);

        mockMvc.perform(put("/api/lessons/update/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatedDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.lessonName").value("Practice for if-else conditions"))
                .andExpect(jsonPath("$.lessonOrder").value(2));

        Mockito.verify(lessonService, Mockito.times(1)).updateLesson(eq(1L), any(LessonDto.class));
    }

    @Test
    void deleteLessonTest() throws Exception {
        Mockito.when(lessonService.deleteLesson(1L)).thenReturn(true);

        mockMvc.perform(delete("/api/lessons/1"))
                .andExpect(status().isOk())
                .andExpect(content().string("true"));

        Mockito.verify(lessonService, Mockito.times(1)).deleteLesson(1L);
    }
}