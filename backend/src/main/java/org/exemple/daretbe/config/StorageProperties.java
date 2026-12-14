package org.exemple.daretbe.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "daret.storage")
public record StorageProperties(
        String type,
        String basePath) {

    public StorageProperties {
        if (type == null || type.isBlank()) {
            type = "local";
        }
        if (basePath == null || basePath.isBlank()) {
            basePath = "./uploads/proofs";
        }
    }
}
