package com.immogest.web.dashboard;

import com.immogest.core.storage.PdfTextRenderer;
import com.immogest.web.dashboard.DashboardReportService.CityDistributionDto;
import com.immogest.web.dashboard.DashboardReportService.DashboardReportDto;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * F-32 exports the dashboard report as a standards-compliant OOXML Excel (.xlsx) workbook
 * or as a Unicode A4 PDF using PdfTextRenderer.
 */
public final class DashboardExportGenerator {

    private DashboardExportGenerator() {
    }

    public static byte[] toPdf(DashboardReportDto report) {
        List<String> lines = new ArrayList<>();
        lines.add("IMMOGEST - RAPPORT TABLEAU DE BORD (F-30 / F-32)");
        lines.add("Portee / Role : " + report.scopeLabel());
        lines.add("Genere le : " + report.generatedAt());
        lines.add("Biens DISPONIBLE : " + report.availableCount());
        lines.add("Biens RESERVE : " + report.reservedCount());
        lines.add("Biens LOUE : " + report.rentedCount());
        lines.add("Biens ARCHIVE : " + report.archivedCount());
        lines.add("Taux d'occupation : " + report.occupancyRatePercent() + " %");
        lines.add("Baux ACTIF : " + report.activeLeasesCount());
        lines.add("Candidatures a traiter : " + report.pendingApplicationsCount());
        lines.add("Visites planifiees : " + report.upcomingVisitsCount());
        lines.add("Honoraires mensuels estimes : " + report.estimatedMonthlyFeesMad() + " MAD");
        if (!report.byCity().isEmpty()) {
            lines.add("Repartition par ville :");
            for (CityDistributionDto city : report.byCity()) {
                lines.add(" - " + city.ville() + " : total=" + city.total()
                        + ", loue=" + city.rented() + ", disponible=" + city.available());
            }
        }
        return new PdfTextRenderer().render(lines);
    }

    public static byte[] toExcelXlsx(DashboardReportDto report) {
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("Indicateur", "Valeur"));
        rows.add(List.of("Portee / Role", report.scopeLabel()));
        rows.add(List.of("Date generation", String.valueOf(report.generatedAt())));
        rows.add(List.of("Biens DISPONIBLE", String.valueOf(report.availableCount())));
        rows.add(List.of("Biens RESERVE", String.valueOf(report.reservedCount())));
        rows.add(List.of("Biens LOUE", String.valueOf(report.rentedCount())));
        rows.add(List.of("Biens ARCHIVE", String.valueOf(report.archivedCount())));
        rows.add(List.of("Taux d'occupation (%)", report.occupancyRatePercent().toPlainString()));
        rows.add(List.of("Baux ACTIF", String.valueOf(report.activeLeasesCount())));
        rows.add(List.of("Candidatures a traiter", String.valueOf(report.pendingApplicationsCount())));
        rows.add(List.of("Visites planifiees", String.valueOf(report.upcomingVisitsCount())));
        rows.add(List.of("Honoraires mensuels estimes (MAD)", report.estimatedMonthlyFeesMad().toPlainString()));
        rows.add(List.of("", ""));
        rows.add(List.of("Ville", "Total", "Loues", "Disponibles"));
        for (CityDistributionDto city : report.byCity()) {
            rows.add(List.of(
                    city.ville(),
                    String.valueOf(city.total()),
                    String.valueOf(city.rented()),
                    String.valueOf(city.available())
            ));
        }

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            writeEntry(zos, "[Content_Types].xml", CONTENT_TYPES_XML);
            writeEntry(zos, "_rels/.rels", RELS_XML);
            writeEntry(zos, "xl/workbook.xml", WORKBOOK_XML);
            writeEntry(zos, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML);
            writeEntry(zos, "xl/worksheets/sheet1.xml", buildSheetXml(rows));
            zos.finish();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot generate XLSX report", ex);
        }
    }

    private static void writeEntry(ZipOutputStream zos, String name, String xml) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(xml.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static String buildSheetXml(List<List<String>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        sb.append("<sheetData>");
        for (int r = 0; r < rows.size(); r++) {
            int rowIdx = r + 1;
            sb.append("<row r=\"").append(rowIdx).append("\">");
            List<String> cols = rows.get(r);
            for (int c = 0; c < cols.size(); c++) {
                String ref = columnLetter(c) + rowIdx;
                String cellVal = escapeXml(cols.get(c));
                sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t>")
                        .append(cellVal)
                        .append("</t></is></c>");
            }
            sb.append("</row>");
        }
        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static String columnLetter(int index) {
        return String.valueOf((char) ('A' + index));
    }

    private static String escapeXml(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static final String CONTENT_TYPES_XML = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                <Default Extension="xml" ContentType="application/xml"/>
                <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
            </Types>
            """;

    private static final String RELS_XML = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>
            """;

    private static final String WORKBOOK_XML = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                      xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                <sheets>
                    <sheet name="Rapport ImmoGest" sheetId="1" r:id="rId1"/>
                </sheets>
            </workbook>
            """;

    private static final String WORKBOOK_RELS_XML = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
            </Relationships>
            """;
}
