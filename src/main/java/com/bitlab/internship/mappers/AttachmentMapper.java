package com.bitlab.internship.mappers;

import com.bitlab.internship.dto.AttachmentDto;
import com.bitlab.internship.model.Attachment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface AttachmentMapper {
    @Mapping(source = "lesson.id", target = "lessonId")
    AttachmentDto toDto(Attachment attachment);

    List<AttachmentDto> toDtoList(List<Attachment> attachments);


}
