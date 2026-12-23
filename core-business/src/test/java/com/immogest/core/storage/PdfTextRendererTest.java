package com.immogest.core.storage;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfTextRendererTest {
    private final PdfTextRenderer renderer = new PdfTextRenderer();

    @Test
    void rendersReadableMultiPagePdfWithFrenchAccents() throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("Etat des lieux - séjour");
        for (int index = 0; index < 110; index++) {
            lines.add("Pièce " + index + " : état BON");
        }

        byte[] bytes = renderer.render(lines);

        try (var document = Loader.loadPDF(bytes)) {
            assertEquals(3, document.getNumberOfPages());
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("séjour"));
            assertTrue(text.contains("Pièce 109"));
        }
    }

    @Test
    void rejectsUnsupportedScriptInsteadOfChangingAName() {
        assertThrows(IllegalArgumentException.class,
                () -> renderer.render(List.of("Locataire: محمد")));
    }
}
