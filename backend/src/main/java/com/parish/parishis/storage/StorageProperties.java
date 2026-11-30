package com.parish.parishis.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** parish.storage.root = folder on disk that holds every uploaded file. Keep it outside the web root. */
@ConfigurationProperties(prefix = "parish.storage")
public record StorageProperties(String root, Long maxBytes) {
    public StorageProperties {
        if (root == null || root.isBlank()) {
            root = "./uploads";
        }
        if (maxBytes == null) {
            maxBytes = 10L * 1024 * 1024;
        }
    }
}
