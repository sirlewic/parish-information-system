package com.parish.parishis.storage;

import com.parish.parishis.domain.enums.FileType;

import java.util.Set;

/** Each kind of upload gets its own folder and its own list of allowed file types. */
public enum StorageCategory {
    CERTIFICATE_TEMPLATES("templates", Set.of(FileType.PDF, FileType.JPG, FileType.PNG)),
    CERTIFICATE_DOCUMENTS("certificates", Set.of(FileType.PDF, FileType.JPG, FileType.PNG)),
    NOTICE_IMAGES("notices", Set.of(FileType.JPG, FileType.PNG));

    private final String folder;
    private final Set<FileType> allowed;

    StorageCategory(String folder, Set<FileType> allowed) {
        this.folder = folder;
        this.allowed = allowed;
    }

    public String folder() { return folder; }
    public boolean allows(FileType t) { return allowed.contains(t); }
}
