package com.bitlab.internship.service.impl;

import com.bitlab.internship.service.FileService;
import io.minio.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {

    private final MinioClient minioClient;

    @Value("${minio.bucket}")
    private String bucket;

    @Override
    public String uploadFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File must not be empty");
        }

        try {
            boolean found = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!found) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
            String originalFileName = file.getOriginalFilename() !=null ? file.getOriginalFilename() : "file";
            String uniqueFileName = UUID.randomUUID()+"_"+originalFileName;

            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(uniqueFileName)
                            .stream(file.getInputStream(), file.getSize(), -1)
                            .contentType(file.getContentType() !=null ?file.getContentType() : "application/octet-stream")
                            .build()
            );
            log.info("Successfully uploaded file '{}' to bucket '{}'",uniqueFileName,bucket);
            return uniqueFileName;
        }catch (Exception e) {
            log.error("Error uploading file to MinIO", e);
            throw new RuntimeException("Failed to upload file: " + e.getMessage(), e);
        }
    }

    @Override
    public InputStreamResource downloadFile(String fileName) {
        try {
            InputStream stream= minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucket)
                            .object(fileName)
                            .build()
            );
            return new InputStreamResource(stream);
        }catch (Exception e){
            log.error("Error downloading file '{}' from MinIO", fileName, e);
            throw new IllegalArgumentException("File not found or cannot be downloaded: "+ fileName, e);
        }
    }
}
