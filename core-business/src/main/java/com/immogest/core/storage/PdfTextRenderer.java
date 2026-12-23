package com.immogest.core.storage;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import jakarta.enterprise.context.ApplicationScoped;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Simple A4 text PDF; rejects glyphs unavailable in the built-in Latin font. */
@ApplicationScoped
public class PdfTextRenderer {
    private static final int MAX_LINE_LENGTH = 82;

    public byte[] render(List<String> paragraphs) {
        if (paragraphs == null || paragraphs.isEmpty()) {
            throw new IllegalArgumentException("PDF content is required");
        }
        try (PDDocument document = new PDDocument()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            List<String> lines = new ArrayList<>();
            for (String paragraph : paragraphs) {
                lines.addAll(wrap(paragraph));
            }
            int index = 0;
            do {
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(font, 11);
                    content.newLineAtOffset(48, 790);
                    int pageLines = 0;
                    while (index < lines.size() && pageLines++ < 47) {
                        content.showText(lines.get(index++));
                        content.newLineAtOffset(0, -15);
                    }
                    // A page holds at most 47 lines, leaving the bottom margin clear.
                    content.endText();
                }
            } while (index < lines.size());
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot render PDF", exception);
        }
    }

    private List<String> wrap(String paragraph) {
        if (paragraph == null) {
            return List.of("");
        }
        String clean = paragraph.replace('\r', ' ').replace('\n', ' ').trim();
        for (int i = 0; i < clean.length(); i++) {
            char character = clean.charAt(i);
            if ((character < 32 || character > 126) && (character < 160 || character > 255)) {
                throw new IllegalArgumentException("PDF text contains unsupported characters");
            }
        }
        if (clean.isEmpty()) {
            return List.of("");
        }
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : clean.split(" +")) {
            while (word.length() > MAX_LINE_LENGTH) {
                if (!line.isEmpty()) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                lines.add(word.substring(0, MAX_LINE_LENGTH));
                word = word.substring(MAX_LINE_LENGTH);
            }
            if (!line.isEmpty() && line.length() + word.length() + 1 > MAX_LINE_LENGTH) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) {
                line.append(' ');
            }
            line.append(word);
        }
        lines.add(line.toString());
        return lines;
    }
}
