package com.parish.parishis.storage;

import com.parish.parishis.domain.enums.FileType;

/** Exactly the metadata the database tables keep. The bytes live on disk at relativePath. */
public record StoredFile(String relativePath, String originalName, FileType fileType, int sizeBytes, String sha256) {
}
