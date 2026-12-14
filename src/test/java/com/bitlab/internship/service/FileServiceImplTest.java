package com.bitlab.internship.service;

import com.bitlab.internship.service.impl.FileServiceImpl;
import io.minio.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.InputStreamResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileServiceImplTest {

    @Mock
    private MinioClient minioClient;

    @InjectMocks
    private FileServiceImpl fileService;

    private final String bucketName = "internship-bucket";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(fileService, "bucket", bucketName);
    }

    @Test
    void uploadFile_BucketExists_UploadsAndReturnsUniqueFileName() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "lecture.pdf",
                "application/pdf",
                "PDF content".getBytes(StandardCharsets.UTF_8)
        );

        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);

        String savedFileName = fileService.uploadFile(file);

        assertNotNull(savedFileName);
        assertTrue(savedFileName.endsWith("_lecture.pdf"));
        verify(minioClient, never()).makeBucket(any(MakeBucketArgs.class));
        verify(minioClient, times(1)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void uploadFile_BucketDoesNotExist_CreatesBucketAndUploads() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.txt",
                "text/plain",
                "Hello MinIO".getBytes(StandardCharsets.UTF_8)
        );

        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(false);

        String savedFileName = fileService.uploadFile(file);

        assertNotNull(savedFileName);
        assertTrue(savedFileName.endsWith("_notes.txt"));
        verify(minioClient, times(1)).makeBucket(any(MakeBucketArgs.class));
        verify(minioClient, times(1)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void uploadFile_EmptyFile_ThrowsIllegalArgumentException() throws Exception {
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "empty.txt",
                "text/plain",
                new byte[0]
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> fileService.uploadFile(emptyFile)
        );

        assertEquals("File must not be empty", exception.getMessage());
        verify(minioClient, never()).putObject(any(PutObjectArgs.class));
    }

    @Test
    void uploadFile_MinioThrowsException_ThrowsRuntimeException() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.pdf",
                "application/pdf",
                "data".getBytes(StandardCharsets.UTF_8)
        );

        when(minioClient.bucketExists(any(BucketExistsArgs.class)))
                .thenThrow(new RuntimeException("MinIO connection failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> fileService.uploadFile(file)
        );

        assertTrue(exception.getMessage().contains("Failed to upload file"));
    }

    @Test
    void downloadFile_Success_ReturnsInputStreamResource() throws Exception {
        String fileName = "uuid_lecture.pdf";
        byte[] content = "File bytes".getBytes(StandardCharsets.UTF_8);

        GetObjectResponse mockResponse = new GetObjectResponse(
                null,
                bucketName,
                null,
                fileName,
                new ByteArrayInputStream(content)
        );

        when(minioClient.getObject(any(GetObjectArgs.class))).thenReturn(mockResponse);

        InputStreamResource resource = fileService.downloadFile(fileName);

        assertNotNull(resource);
        assertArrayEquals(content, resource.getInputStream().readAllBytes());
        verify(minioClient, times(1)).getObject(any(GetObjectArgs.class));
    }

    @Test
    void downloadFile_FileNotFound_ThrowsIllegalArgumentException() throws Exception {
        String fileName = "missing.pdf";

        when(minioClient.getObject(any(GetObjectArgs.class)))
                .thenThrow(new RuntimeException("Object does not exist"));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> fileService.downloadFile(fileName)
        );

        assertTrue(exception.getMessage().contains("File not found or cannot be downloaded"));
    }
}