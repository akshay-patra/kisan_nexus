package com.kisannexus.common.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Stores uploaded verification documents, avatars, supply evidence, and chat/order
 * attachments inside a private non-webroot directory with path-traversal protection.
 */
@Service
public class PrivateStorageService {

    private static final Logger log = LoggerFactory.getLogger(PrivateStorageService.class);
    private static final long MAX_FILE_SIZE_BYTES = 6L * 1024 * 1024;

    private static final Map<String, String> IMAGE_MIME_TO_EXT = Map.of(
            "image/jpeg", ".jpg",
            "image/jpg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );

    private static final Map<String, String> DOCUMENT_MIME_TO_EXT = Map.of(
            "image/jpeg", ".jpg",
            "image/jpg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "application/pdf", ".pdf"
    );

    private static final Set<String> ALLOWED_IMAGE_EXTS = Set.of(".jpg", ".jpeg", ".png", ".webp");
    private static final Set<String> ALLOWED_DOC_EXTS = Set.of(".jpg", ".jpeg", ".png", ".webp", ".pdf");

    private final Path rootDir;

    public PrivateStorageService(
            @Value("${app.storage.private-dir:./uploads/private}") String privateDir
    ) {
        this.rootDir = Path.of(privateDir).toAbsolutePath().normalize();
    }

    public StoredFileResult storeImage(MultipartFile file, String relativeDirectory) {
        ValidatedFile validated = validateAndRead(file, false);
        String storageKey = writeFile(validated.bytes(), relativeDirectory, validated.extension());
        return new StoredFileResult(
                storageKey,
                validated.originalFileName(),
                validated.contentType(),
                validated.bytes().length
        );
    }

    public StoredHashedFileResult storeHashedImage(MultipartFile file, String relativeDirectory) {
        ValidatedFile validated = validateAndRead(file, false);
        String storageKey = writeFile(validated.bytes(), relativeDirectory, validated.extension());
        String sha256Hash = sha256Hex(validated.bytes());
        return new StoredHashedFileResult(
                storageKey,
                validated.originalFileName(),
                validated.contentType(),
                validated.bytes().length,
                sha256Hash
        );
    }

    public StoredFileResult storeDocument(MultipartFile file, String relativeDirectory) {
        ValidatedFile validated = validateAndRead(file, true);
        String storageKey = writeFile(validated.bytes(), relativeDirectory, validated.extension());
        return new StoredFileResult(
                storageKey,
                validated.originalFileName(),
                validated.contentType(),
                validated.bytes().length
        );
    }

    public StoredHashedFileResult storeHashedDocument(MultipartFile file, String relativeDirectory) {
        ValidatedFile validated = validateAndRead(file, true);
        String storageKey = writeFile(validated.bytes(), relativeDirectory, validated.extension());
        String sha256Hash = sha256Hex(validated.bytes());
        return new StoredHashedFileResult(
                storageKey,
                validated.originalFileName(),
                validated.contentType(),
                validated.bytes().length,
                sha256Hash
        );
    }

    public byte[] loadFileBytes(String storageKey) {
        Path target = resolveStorageKey(storageKey);
        if (!Files.isRegularFile(target)) {
            throw new IllegalArgumentException("Stored file not found");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to read stored file", ex);
        }
    }

    public void deleteIfExists(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Path target = resolveStorageKey(storageKey);
            Files.deleteIfExists(target);
        } catch (IllegalArgumentException ex) {
            log.warn("Ignored invalid storage key during delete: {}", ex.getMessage());
        } catch (IOException ex) {
            log.warn("Failed to delete private storage object: {}", ex.getMessage());
        }
    }

    private ValidatedFile validateAndRead(MultipartFile file, boolean allowPdf) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file must not be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Uploaded file exceeds 6 MB limit");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to read uploaded file", ex);
        }
        if (bytes.length == 0) {
            throw new IllegalArgumentException("Uploaded file must not be empty");
        }
        if (bytes.length > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Uploaded file exceeds 6 MB limit");
        }

        String sanitizedName = sanitizeOriginalFileName(file.getOriginalFilename());
        ResolvedMedia media = resolveMediaType(file.getContentType(), sanitizedName, allowPdf);
        validateMagicBytes(bytes, media.contentType());
        return new ValidatedFile(bytes, sanitizedName, media.contentType(), media.extension());
    }

    private void validateMagicBytes(byte[] bytes, String canonicalContentType) {
        boolean matches = switch (canonicalContentType) {
            case "application/pdf" -> bytes.length >= 5
                    && bytes[0] == 0x25 // %
                    && bytes[1] == 0x50 // P
                    && bytes[2] == 0x44 // D
                    && bytes[3] == 0x46 // F
                    && bytes[4] == 0x2D; // -
            case "image/jpeg" -> bytes.length >= 3
                    && (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8
                    && (bytes[2] & 0xFF) == 0xFF;
            case "image/png" -> bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89
                    && bytes[1] == 0x50
                    && bytes[2] == 0x4E
                    && bytes[3] == 0x47
                    && bytes[4] == 0x0D
                    && bytes[5] == 0x0A
                    && bytes[6] == 0x1A
                    && bytes[7] == 0x0A;
            case "image/webp" -> bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            default -> false;
        };
        if (!matches) {
            throw new IllegalArgumentException("File content does not match declared " + canonicalContentType + " signature");
        }
    }

    private ResolvedMedia resolveMediaType(String rawContentType, String sanitizedName, boolean allowPdf) {
        String normalizedMime = rawContentType == null
                ? ""
                : rawContentType.split(";")[0].trim().toLowerCase(Locale.ROOT);

        Map<String, String> mimeMap = allowPdf ? DOCUMENT_MIME_TO_EXT : IMAGE_MIME_TO_EXT;
        if (mimeMap.containsKey(normalizedMime)) {
            String ext = mimeMap.get(normalizedMime);
            String canonicalMime = "image/jpg".equals(normalizedMime) ? "image/jpeg" : normalizedMime;
            return new ResolvedMedia(canonicalMime, ext);
        }

        // Only infer from extension when browser/client sends generic binary MIME.
        if (normalizedMime.isEmpty() || "application/octet-stream".equals(normalizedMime)) {
            String lowerName = sanitizedName.toLowerCase(Locale.ROOT);
            int dot = lowerName.lastIndexOf('.');
            String ext = dot >= 0 ? lowerName.substring(dot) : "";
            Set<String> allowedExts = allowPdf ? ALLOWED_DOC_EXTS : ALLOWED_IMAGE_EXTS;
            if (allowedExts.contains(ext)) {
                return switch (ext) {
                    case ".jpg", ".jpeg" -> new ResolvedMedia("image/jpeg", ".jpg");
                    case ".png" -> new ResolvedMedia("image/png", ".png");
                    case ".webp" -> new ResolvedMedia("image/webp", ".webp");
                    case ".pdf" -> new ResolvedMedia("application/pdf", ".pdf");
                    default -> throw new IllegalArgumentException("Unsupported file type");
                };
            }
        }

        throw new IllegalArgumentException(
                allowPdf
                        ? "Unsupported document type. Allowed: JPEG, PNG, WEBP, PDF"
                        : "Unsupported image type. Allowed: JPEG, PNG, WEBP"
        );
    }

    private String writeFile(byte[] bytes, String relativeDirectory, String extension) {
        Path targetDir = resolveRelativeDirectory(relativeDirectory);
        try {
            Files.createDirectories(targetDir);
            Path targetFile = targetDir.resolve(UUID.randomUUID() + extension).normalize();
            if (!targetFile.startsWith(rootDir)) {
                throw new IllegalArgumentException("Invalid storage path");
            }
            Files.write(targetFile, bytes);
            return rootDir.relativize(targetFile).toString().replace('\\', '/');
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to persist private file", ex);
        }
    }

    private Path resolveRelativeDirectory(String relativeDirectory) {
        if (relativeDirectory == null || relativeDirectory.isBlank()) {
            throw new IllegalArgumentException("Storage directory must not be blank");
        }
        String normalized = relativeDirectory.trim().replace('\\', '/');
        if (normalized.startsWith("/") || normalized.contains("..") || normalized.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Invalid storage directory path");
        }
        Path resolved = rootDir.resolve(normalized).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new IllegalArgumentException("Invalid storage directory path");
        }
        return resolved;
    }

    private Path resolveStorageKey(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new IllegalArgumentException("Storage key must not be blank");
        }
        String normalized = storageKey.trim().replace('\\', '/');
        if (normalized.startsWith("/") || normalized.contains("..") || normalized.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        Path resolved = rootDir.resolve(normalized).normalize();
        if (!resolved.startsWith(rootDir) || resolved.equals(rootDir)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return resolved;
    }

    private static String sanitizeOriginalFileName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "upload";
        }
        String baseName = rawName.replace('\\', '/');
        int slash = baseName.lastIndexOf('/');
        if (slash >= 0) {
            baseName = baseName.substring(slash + 1);
        }
        String cleaned = baseName.replaceAll("[\\p{Cntrl}]", "").trim();
        if (cleaned.isEmpty()) {
            return "upload";
        }
        return cleaned.length() > 200 ? cleaned.substring(0, 200) : cleaned;
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private record ValidatedFile(byte[] bytes, String originalFileName, String contentType, String extension) {}

    private record ResolvedMedia(String contentType, String extension) {}

    public record StoredFileResult(
            String storageKey,
            String originalFileName,
            String contentType,
            long fileSizeBytes
    ) {}

    public record StoredHashedFileResult(
            String storageKey,
            String originalFileName,
            String contentType,
            long fileSizeBytes,
            String sha256Hash
    ) {}
}
