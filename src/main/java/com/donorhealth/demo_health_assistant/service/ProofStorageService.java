package com.donorhealth.demo_health_assistant.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Stores prescription / hospital proof files on the local file system.
 *
 * Safety measures:
 *  - only PDF, JPEG and PNG are accepted, checked by declared type AND by the file's first bytes
 *  - maximum size of 5 MB
 *  - the original file name is never used; files are saved as UUID + extension
 *  - every path is resolved inside the upload directory (no path traversal)
 */
@Service
public class ProofStorageService {

    private static final Logger log = LoggerFactory.getLogger(ProofStorageService.class);

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024; // 5 MB

    private static final Map<String, String> ALLOWED_TYPES = Map.of(
            "application/pdf", "pdf",
            "image/jpeg", "jpg",
            "image/png", "png"
    );

    private static final Pattern STORED_NAME = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(pdf|jpg|png)$");

    private final Path root;

    public ProofStorageService(@Value("${file.upload-dir:uploads/prescriptions}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new ProofStorageException("Could not create the upload directory: " + root, e);
        }
    }

    /**
     * Validates and saves the file.
     *
     * @return the stored file name (UUID + extension) to save in the database
     */
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ProofStorageException("Please upload the doctor's prescription or hospital proof.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new ProofStorageException("The file is too large. The maximum allowed size is 5 MB.");
        }

        String extension = validatedExtension(file);
        String storedName = UUID.randomUUID() + "." + extension;
        Path target = resolveInsideRoot(storedName);

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target);
        } catch (IOException e) {
            throw new ProofStorageException("Could not save the uploaded file. Please try again.", e);
        }
        return storedName;
    }

    /** Returns the stored file as a resource, or throws if it does not exist. */
    public Resource load(String storedName) {
        Path file = resolveInsideRoot(storedName);
        Resource resource = new FileSystemResource(file);
        if (!resource.exists() || !resource.isReadable()) {
            throw new ProofStorageException("The proof file could not be found.");
        }
        return resource;
    }

    /** Content type to send to the browser, based on the stored extension. */
    public String contentTypeFor(String storedName) {
        String lower = storedName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        return "image/jpeg";
    }

    /** Deletes a stored file. Never throws; used to clean up after a failed save. */
    public void delete(String storedName) {
        try {
            Files.deleteIfExists(resolveInsideRoot(storedName));
        } catch (IOException | ProofStorageException e) {
            log.warn("Could not delete proof file {}: {}", storedName, e.getMessage());
        }
    }

    // ---------------------------------------------------------------- helpers

    private String validatedExtension(MultipartFile file) {
        String declaredType = file.getContentType() == null
                ? ""
                : file.getContentType().split(";")[0].trim().toLowerCase(Locale.ROOT);

        String extension = ALLOWED_TYPES.get(declaredType);
        if (extension == null) {
            throw new ProofStorageException("Only PDF, JPG or PNG files are allowed.");
        }

        byte[] header;
        try (InputStream in = file.getInputStream()) {
            header = in.readNBytes(8);
        } catch (IOException e) {
            throw new ProofStorageException("Could not read the uploaded file. Please try again.", e);
        }

        if (!matchesSignature(extension, header)) {
            throw new ProofStorageException(
                    "The file content does not match its type. Please upload a genuine PDF, JPG or PNG.");
        }
        return extension;
    }

    private boolean matchesSignature(String extension, byte[] header) {
        return switch (extension) {
            case "pdf" -> startsWith(header, 0x25, 0x50, 0x44, 0x46, 0x2D);                  // %PDF-
            case "jpg" -> startsWith(header, 0xFF, 0xD8, 0xFF);                               // JPEG
            case "png" -> startsWith(header, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A); // PNG
            default -> false;
        };
    }

    private static boolean startsWith(byte[] data, int... expected) {
        if (data.length < expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((data[i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }

    private Path resolveInsideRoot(String storedName) {
        if (storedName == null || !STORED_NAME.matcher(storedName).matches()) {
            throw new ProofStorageException("Invalid file name.");
        }
        Path resolved = root.resolve(storedName).normalize();
        if (!resolved.startsWith(root)) {
            throw new ProofStorageException("Invalid file path.");
        }
        return resolved;
    }
}
