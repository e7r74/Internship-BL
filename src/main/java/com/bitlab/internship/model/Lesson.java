package com.bitlab.internship.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_lesson")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@ToString(exclude = "chapter")
@Builder
public class Lesson {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String name;
    private String description;
    private String content;
    @Column(name = "\"order\"")
    private int order;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chapter_id", nullable = false)
    private Chapter chapter;
    @CreationTimestamp
    @Column(name = "created_time", updatable = false)
    private LocalDateTime createdTime;
    @UpdateTimestamp
    @Column(name = "update_time")
    private LocalDateTime updateTime;

}
