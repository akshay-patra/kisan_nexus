package com.kisannexus.common.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PrivateStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void storesLoadsHashesAndDeletesPrivateImagesSafely() {
        PrivateStorageService service = new PrivateStorageService(tempDir.toString());
        byte[] content = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46};
        MockMultipartFile file = new MockMultipartFile("file", "../evil/photo.jpg", "image/jpeg", content);

        PrivateStorageService.StoredHashedFileResult stored = service.storeHashedImage(file, "farmer-10/supply-2");
        assertTrue(stored.storageKey().startsWith("farmer-10/supply-2/"));
        assertTrue(stored.storageKey().endsWith(".jpg"));
        assertEquals("photo.jpg", stored.originalFileName());
        assertEquals("image/jpeg", stored.contentType());
        assertEquals(content.length, stored.fileSizeBytes());
        assertEquals(64, stored.sha256Hash().length());

        assertArrayEquals(content, service.loadFileBytes(stored.storageKey()));

        service.deleteIfExists(stored.storageKey());
        assertThrows(IllegalArgumentException.class, () -> service.loadFileBytes(stored.storageKey()));
    }

    @Test
    void rejectsPathTraversalEmptyFilesAndUnsupportedTypes() {
        PrivateStorageService service = new PrivateStorageService(tempDir.toString());

        MockMultipartFile validPdf = new MockMultipartFile(
                "file", "kyc.pdf", "application/pdf", "%PDF-1.4\n%test-content".getBytes(StandardCharsets.UTF_8));
        PrivateStorageService.StoredFileResult storedDoc = service.storeDocument(validPdf, "farmer-1/docs");
        assertTrue(storedDoc.storageKey().endsWith(".pdf"));

        PrivateStorageService.StoredHashedFileResult hashedDoc = service.storeHashedDocument(validPdf, "farmer-1/proofs");
        assertTrue(hashedDoc.storageKey().endsWith(".pdf"));
        assertEquals(64, hashedDoc.sha256Hash().length());
        assertEquals("application/pdf", hashedDoc.contentType());

        MockMultipartFile spoofedPdf = new MockMultipartFile(
                "file", "fake.pdf", "application/pdf", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> service.storeHashedDocument(spoofedPdf, "farmer-1/proofs"));

        MockMultipartFile spoofedJpg = new MockMultipartFile(
                "file", "fake.jpg", "image/jpeg", "MZ_EXECUTABLE".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> service.storeHashedImage(spoofedJpg, "farmer-1/images"));

        MockMultipartFile htmlUpload = new MockMultipartFile("file", "xss.html", "text/html", "<script>".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> service.storeDocument(htmlUpload, "farmer-1/docs"));
        assertThrows(IllegalArgumentException.class, () -> service.storeImage(validPdf, "farmer-1/avatar"));
        assertThrows(IllegalArgumentException.class, () -> service.storeDocument(validPdf, "../escape"));
        assertThrows(IllegalArgumentException.class, () -> service.loadFileBytes("../escape.txt"));

        MockMultipartFile empty = new MockMultipartFile("file", "empty.jpg", "image/jpeg", new byte[0]);
        assertThrows(IllegalArgumentException.class, () -> service.storeImage(empty, "farmer-1/avatar"));
    }
}
