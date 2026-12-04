package com.davivienda.docsearch;

import com.davivienda.docsearch.application.port.in.ProcessDocumentUseCase;
import com.davivienda.docsearch.application.port.out.DocumentEventsPort;
import com.davivienda.docsearch.application.port.out.JobPublisherPort;
import com.davivienda.docsearch.shared.config.RabbitConfig;
import com.davivienda.docsearch.shared.config.RabbitTemplateConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integración crítica: upload + indexación + FTS (tsvector/GIN) sin LIKE.
 * RabbitMQ se excluye; el job de indexación se dispara de forma síncrona en el test.
 */
@SpringBootTest(classes = DocumentSearchIntegrationTest.TestApplication.class)
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class DocumentSearchIntegrationTest {

    private static final Path STORAGE_DIR;

    static {
        try {
            STORAGE_DIR = Files.createTempDirectory("docsearch-it");
        } catch (Exception ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("docsearch")
            .withUsername("docsearch")
            .withPassword("docsearch");

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("app.storage.path", () -> STORAGE_DIR.toAbsolutePath().toString());
        registry.add("app.search.language", () -> "spanish");
        registry.add("app.cors.allowed-origins[0]", () -> "http://localhost:3000");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProcessDocumentUseCase processDocumentUseCase;

    @Test
    void uploadIndexesAndSearchesWithPostgresFts() throws Exception {
        String body = """
                Arquitectura hexagonal con Spring Boot.
                Indexación asíncrona mediante RabbitMQ y búsqueda con tsvector.
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "arquitectura.md",
                "text/markdown",
                body.getBytes(StandardCharsets.UTF_8)
        );

        MvcResult upload = mockMvc.perform(multipart("/api/documents")
                        .file(file)
                        .param("title", "Guía IT")
                        .param("author", "QA")
                        .param("category", "Arquitectura")
                        .param("tags", "hexagonal,spring")
                        .param("version", "1.0"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PROCESANDO"))
                .andExpect(jsonPath("$.id").exists())
                .andReturn();

        UUID documentId = UUID.fromString(
                com.jayway.jsonpath.JsonPath.read(upload.getResponse().getContentAsString(), "$.id")
        );

        processDocumentUseCase.process(documentId);

        mockMvc.perform(get("/api/documents/{id}", documentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INDEXADO"));

        MvcResult search = mockMvc.perform(get("/api/documents/search")
                        .param("q", "hexagonal")
                        .param("page", "0")
                        .param("pageSize", "10")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].highlight").value(org.hamcrest.Matchers.containsString("hexagonal")))
                .andExpect(jsonPath("$.tookMs").exists())
                .andReturn();

        String payload = search.getResponse().getContentAsString();
        long tookMs = ((Number) com.jayway.jsonpath.JsonPath.read(payload, "$.tookMs")).longValue();
        assertThat(tookMs).isLessThan(1000);
    }

    @SpringBootApplication(exclude = RabbitAutoConfiguration.class)
    @ConfigurationPropertiesScan
    @ComponentScan(
            basePackages = "com.davivienda.docsearch",
            excludeFilters = {
                    @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
                            DocSearchApplication.class,
                            RabbitConfig.class,
                            RabbitTemplateConfig.class
                    }),
                    @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.davivienda\\.docsearch\\.adapter\\.(in|out)\\.messaging\\..*")
            }
    )
    static class TestApplication {

        @Bean
        JobPublisherPort jobPublisherPort() {
            return documentId -> {
                // no-op: el test invoca ProcessDocumentUseCase manualmente
            };
        }

        @Bean
        DocumentEventsPort documentEventsPort() {
            return event -> {
                // no-op en este escenario de integración FTS
            };
        }
    }
}
