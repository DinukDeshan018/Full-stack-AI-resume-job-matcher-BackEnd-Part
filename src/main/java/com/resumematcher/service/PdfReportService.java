package com.resumematcher.service;

import com.resumematcher.entity.JobAnalysis;
import com.resumematcher.exception.ApiException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

/**
 * Renders a JobAnalysis result as a simple, clean one-page PDF report using Apache PDFBox
 * (the same dependency already used for reading resumes, so no new libraries needed).
 */
@Service
public class PdfReportService {

    private static final float MARGIN = 50;
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    public byte[] generateReport(JobAnalysis analysis) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            PDType1Font titleFont = PDType1Font.HELVETICA_BOLD;
            PDType1Font headingFont = PDType1Font.HELVETICA_BOLD;
            PDType1Font bodyFont = PDType1Font.HELVETICA;

            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                float y = PAGE_HEIGHT - MARGIN;

                // Title
                y = writeLine(stream, titleFont, 20, MARGIN, y, "ResumeMatch - Analysis Report");
                y -= 6;
                y = writeLine(stream, bodyFont, 10, MARGIN, y,
                        "Generated on " + analysis.getCreatedAt().format(DATE_FORMAT));
                y -= 20;

                // Match score
                y = writeLine(stream, headingFont, 14, MARGIN, y,
                        "Match Score: " + analysis.getMatchScore() + "%");
                y -= 20;

                // Missing keywords
                List<String> missingKeywords = splitOrEmpty(analysis.getMissingKeywords(), ",");
                y = writeLine(stream, headingFont, 13, MARGIN, y, "Missing Keywords");
                y -= 16;
                if (missingKeywords.isEmpty()) {
                    y = writeWrapped(stream, bodyFont, 11, MARGIN, y, "None - great coverage!");
                } else {
                    y = writeWrapped(stream, bodyFont, 11, MARGIN, y, String.join(", ", missingKeywords));
                }
                y -= 20;

                // Suggestions
                List<String> suggestions = splitOrEmpty(analysis.getSuggestions(), "\\|\\|\\|");
                y = writeLine(stream, headingFont, 13, MARGIN, y, "Suggestions");
                y -= 16;
                for (String suggestion : suggestions) {
                    y = writeWrapped(stream, bodyFont, 11, MARGIN, y, "\u2022 " + suggestion);
                    y -= 6;
                }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();

        } catch (IOException e) {
            throw new ApiException("Failed to generate PDF report: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private float writeLine(PDPageContentStream stream, PDType1Font font, float fontSize,
                             float x, float y, String text) throws IOException {
        stream.beginText();
        stream.setFont(font, fontSize);
        stream.newLineAtOffset(x, y);
        stream.showText(text);
        stream.endText();
        return y - (fontSize + 4);
    }

    /**
     * Very small word-wrap helper so long lines (suggestions, keyword lists) don't run off the page edge.
     */
    private float writeWrapped(PDPageContentStream stream, PDType1Font font, float fontSize,
                                float x, float y, String text) throws IOException {
        float maxWidth = PAGE_WIDTH - (2 * MARGIN);
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        float currentY = y;

        for (String word : words) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            float width = font.getStringWidth(candidate) / 1000 * fontSize;

            if (width > maxWidth) {
                currentY = writeLine(stream, font, fontSize, x, currentY, line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) {
            currentY = writeLine(stream, font, fontSize, x, currentY, line.toString());
        }
        return currentY;
    }

    private List<String> splitOrEmpty(String value, String delimiter) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.asList(value.split(delimiter));
    }
}
