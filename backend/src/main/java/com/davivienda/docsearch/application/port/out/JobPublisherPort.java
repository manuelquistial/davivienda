package com.davivienda.docsearch.application.port.out;

import java.util.UUID;

public interface JobPublisherPort {
    void publishIndexJob(UUID documentId);
}
