package com.bitlab.internship.service;

import com.bitlab.internship.dto.CourseDto;
import com.bitlab.internship.model.Course;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;


public interface CourseService {

    Page<CourseDto> getAllCourse(Pageable pageable);
    CourseDto getByIdCourse(Long id);
    CourseDto createCourse(CourseDto courseDto);
    CourseDto updateCourse(Long id, CourseDto courseDto);
    boolean deleteCourse(Long id);
}
