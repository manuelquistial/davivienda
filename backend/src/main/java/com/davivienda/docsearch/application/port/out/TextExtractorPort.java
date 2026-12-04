package com.davivienda.docsearch.application.port.out;

public interface TextExtractorPort {
    String extract(String originalFilename, String contentType, byte[] content);
}
