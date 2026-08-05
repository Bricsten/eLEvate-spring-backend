package com.scorm.elevate.utils.inMemoryMultipartFile;

import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * A lightweight in-memory {@link MultipartFile} backed by a byte array, used to feed already-stored
 * package bytes (e.g. a previous version downloaded from MinIO) back through code paths that expect
 * a MultipartFile — without pulling in the test-scoped MockMultipartFile.
 */
public class InMemoryMultipartFile implements MultipartFile {

    private final byte[] content;
    private final String name;
    private final String originalFilename;
    private final String contentType;

    public InMemoryMultipartFile(byte[] content, String name, String originalFilename, String contentType) {
        this.content = content != null ? content : new byte[0];
        this.name = name;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getOriginalFilename() {
        return originalFilename;
    }

    @Override
    public String getContentType() {
        return contentType;
    }

    @Override
    public boolean isEmpty() {
        return content.length == 0;
    }

    @Override
    public long getSize() {
        return content.length;
    }

    @Override
    public byte[] getBytes() {
        return content;
    }

    @Override
    public InputStream getInputStream() {
        return new ByteArrayInputStream(content);
    }

    @Override
    public void transferTo(Path dest) throws IOException {
        try (OutputStream out = Files.newOutputStream(dest)) {
            out.write(content);
        }
    }

    @Override
    public void transferTo(java.io.File dest) throws IOException {
        try (OutputStream out = Files.newOutputStream(dest.toPath())) {
            out.write(content);
        }
    }
}
