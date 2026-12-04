package com.davivienda.docsearch.application.port.out;

import java.io.InputStream;

public interface FileStoragePort {
    String store(String documentId, String originalFilename, byte[] content);

    InputStream open(String storagePath);

    byte[] readAll(String storagePath);
}
