package com.parish.parishis.storage;

import com.parish.parishis.domain.enums.FileType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * Files on disk, metadata in the database.
 * <p>
 * - The disk name is a random UUID; the user's file name is kept only as metadata.
 * - The type is decided from the file's first bytes, and the extension must agree with it.
 * - Paths are resolved against the storage root and refused if they escape it.
 * - If the surrounding transaction rolls back, the file just written is deleted.
 */
@Slf4j
@Service
public class FileStorageService {

    private final Path root;
    private final long maxBytes;

    public FileStorageService(StorageProperties props) {
        this.root = Path.of(props.root()).toAbsolutePath().normalize();
        this.maxBytes = props.maxBytes();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create upload folder " + root, e);
        }
    }

    public StoredFile store(MultipartFile upload, StorageCategory category) {
        if (upload == null || upload.isEmpty()) {
            throw new StorageException("Choose a file to upload.");
        }
        if (upload.getSize() > maxBytes) {
            throw new StorageException("That file is larger than " + (maxBytes / (1024 * 1024)) + " MB.");
        }

        String originalName = cleanName(upload.getOriginalFilename());
        FileType type = detectType(upload);
        if (!extensionMatches(originalName, type)) {
            throw new StorageException("The file name does not match its content.");
        }
        if (!category.allows(type)) {
            throw new StorageException("That file type is not allowed here.");
        }

        LocalDate today = LocalDate.now();
        String relative = "%s/%d/%02d/%s.%s".formatted(category.folder(), today.getYear(), today.getMonthValue(),
                UUID.randomUUID(), type.name().toLowerCase(Locale.ROOT));
        Path target = resolve(relative);

        try {
            Files.createDirectories(target.getParent());
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            long written;
            try (InputStream in = new DigestInputStream(upload.getInputStream(), sha)) {
                Files.copy(in, target);          // fails if the name already exists; names are unique anyway
                written = Files.size(target);
            }
            if (written > maxBytes) {
                Files.deleteIfExists(target);
                throw new StorageException("That file is too large.");
            }
            deleteIfRolledBack(relative);
            return new StoredFile(relative, originalName, type, (int) written, HexFormat.of().formatHex(sha.digest()));
        } catch (IOException | NoSuchAlgorithmException e) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) { /* nothing more to do */ }
            throw new StorageException("The file could not be saved. Try again.", e);
        }
    }

    /**
     * For downloads. The caller must already have checked that this user may see the record.
     */
    public Resource load(String relativePath) {
        Path p = resolve(relativePath);
        if (!Files.isRegularFile(p)) {
            throw new StorageException("The file is missing from storage.");
        }
        return new PathResource(p);
    }

    public void deleteQuietly(String relativePath) {
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (IOException | RuntimeException e) {
            log.warn("Could not delete stored file {}", relativePath, e);
        }
    }

    // ------------------------------------------------------------------

    private Path resolve(String relative) {
        Path p = root.resolve(relative).normalize();
        if (!p.startsWith(root)) {
            throw new StorageException("Invalid file path.");
        }
        return p;
    }

    private void deleteIfRolledBack(String relative) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        deleteQuietly(relative);
                    }
                }
            });
        }
    }

    private static FileType detectType(MultipartFile f) {
        byte[] h = new byte[8];
        int n;
        try (InputStream in = f.getInputStream()) {
            n = in.readNBytes(h, 0, h.length);
        } catch (IOException e) {
            throw new StorageException("The file could not be read.", e);
        }
        if (n >= 5 && h[0] == '%' && h[1] == 'P' && h[2] == 'D' && h[3] == 'F' && h[4] == '-') {
            return FileType.PDF;
        }
        if (n >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G'
                && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A) {
            return FileType.PNG;
        }
        if (n >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
            return FileType.JPG;
        }
        throw new StorageException("Only PDF, JPG and PNG files are accepted.");
    }

    private static boolean extensionMatches(String name, FileType type) {
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        return switch (type) {
            case PDF -> ext.equals("pdf");
            case PNG -> ext.equals("png");
            case JPG -> ext.equals("jpg") || ext.equals("jpeg");
        };
    }

    /**
     * Keep only the file-name part, drop control characters, and fit the 150-character column.
     */
    private static String cleanName(String raw) {
        String n = raw == null ? "" : raw.replace('\\', '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "").trim();
        if (n.isEmpty()) {
            throw new StorageException("The file has no name.");
        }
        if (n.length() > 150) {
            int dot = n.lastIndexOf('.');
            String ext = dot > 0 && n.length() - dot <= 10 ? n.substring(dot) : "";
            n = n.substring(0, 150 - ext.length()) + ext;
        }
        return n;
    }
}
