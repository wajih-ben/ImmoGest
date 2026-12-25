package com.immogest.core.storage;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import jakarta.enterprise.context.ApplicationScoped;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Simple A4 text PDF with an embedded Unicode font. */
@ApplicationScoped
public class PdfTextRenderer {
    private static final float FONT_SIZE = 11;
    private static final float LEFT_MARGIN = 48;
    private static final float MAX_LINE_WIDTH = PDRectangle.A4.getWidth() - LEFT_MARGIN * 2;

    public byte[] render(List<String> paragraphs) {
        if (paragraphs == null || paragraphs.isEmpty()) {
            throw new IllegalArgumentException("PDF content is required");
        }
        InputStream fontResource = getClass().getResourceAsStream("/fonts/NotoSans-Regular.ttf");
        if (fontResource == null) {
            throw new IllegalStateException("Bundled PDF font is missing");
        }
        try (PDDocument document = new PDDocument(); InputStream fontSource = fontResource) {
            PDType0Font font = PDType0Font.load(document, fontSource, true);
            List<String> lines = new ArrayList<>();
            for (String paragraph : paragraphs) {
                lines.addAll(wrap(paragraph, font));
            }
            int index = 0;
            do {
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(font, FONT_SIZE);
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

    private List<String> wrap(String paragraph, PDFont font) {
        if (paragraph == null) {
            return List.of("");
        }
        String clean = paragraph.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ').trim();
        if (clean.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("PDF text contains control characters");
        }
        if (clean.isEmpty()) {
            return List.of("");
        }
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : clean.split(" +")) {
            if (!line.isEmpty() && !fits(font, line + " " + word)) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (fits(font, word)) {
                if (!line.isEmpty()) {
                    line.append(' ');
                }
                line.append(word);
                continue;
            }
            for (int offset = 0; offset < word.length();) {
                int codePoint = word.codePointAt(offset);
                String glyph = new String(Character.toChars(codePoint));
                if (!line.isEmpty() && !fits(font, line + glyph)) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                if (!fits(font, glyph)) {
                    throw new IllegalArgumentException("PDF glyph exceeds the page width");
                }
                line.append(glyph);
                offset += Character.charCount(codePoint);
            }
        }
        lines.add(line.toString());
        return lines;
    }

    private boolean fits(PDFont font, String text) {
        try {
            return font.getStringWidth(text) * FONT_SIZE / 1000 <= MAX_LINE_WIDTH;
        } catch (IOException | IllegalArgumentException invalidGlyph) {
            throw new IllegalArgumentException("PDF text contains a glyph unavailable in the bundled font",
                    invalidGlyph);
        }
    }
}
