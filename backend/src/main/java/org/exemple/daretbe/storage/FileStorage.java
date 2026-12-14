package org.exemple.daretbe.storage;

import org.springframework.core.io.Resource;

public interface FileStorage {

    String save(byte[] content, String safeExtension);

    Resource load(String storedFilename);

    void delete(String storedFilename);
}
