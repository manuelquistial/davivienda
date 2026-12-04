package com.davivienda.docsearch.adapter.out.extraction;

import com.davivienda.docsearch.application.port.out.TextExtractorPort;
import com.davivienda.docsearch.shared.error.ValidationException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
public class CompositeTextExtractor implements TextExtractorPort {

    @Override
    public String extract(String originalFilename, String contentType, byte[] content) {
        String extension = extensionOf(originalFilename);
        String type = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);

        if ("pdf".equals(extension) || type.contains("pdf")) {
            return extractPdf(content);
        }
        if ("txt".equals(extension) || "md".equals(extension) || "markdown".equals(extension)
                || type.startsWith("text/")) {
            return new String(content, StandardCharsets.UTF_8);
        }
        throw new ValidationException("No hay extractor para el tipo: " + originalFilename);
    }

    private String extractPdf(byte[] content) {
        try (PDDocument document = Loader.loadPDF(content)) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        } catch (IOException ex) {
            throw new ValidationException("Error extrayendo PDF: " + ex.getMessage());
        }
    }

    private static String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int idx = filename.lastIndexOf('.');
        if (idx < 0) {
            return "";
        }
        return filename.substring(idx + 1).toLowerCase(Locale.ROOT);
    }
}
