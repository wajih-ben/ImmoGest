package com.immogest.web.servlet;

import com.immogest.core.dto.DocumentBienDto;
import com.immogest.core.dto.DownloadDto;
import com.immogest.core.ejb.DocumentBienService;
import com.immogest.core.ejb.PrivateDocumentService;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.FormInputs;
import com.immogest.web.support.UiReferenceService;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * F-04 / F-14 property document upload, listing, and private download controller.
 * Routes:
 *   GET/POST /gestion/documents?bienId=...
 *   GET /gestion/documents/{docId}/telechargement
 *   GET /gestion/documents/baux/{leaseId}/pdf
 *   GET /gestion/documents/edl/{inspectionId}/pdf
 */
@WebServlet(urlPatterns = {"/gestion/documents", "/gestion/documents/*"})
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = PropertyDocumentsServlet.MAX_UPLOAD_BYTES,
        maxRequestSize = PropertyDocumentsServlet.MAX_UPLOAD_BYTES + 1024 * 1024
)
public class PropertyDocumentsServlet extends HttpServlet {

    public static final String VIEW_DOCUMENTS = "/WEB-INF/jsp/gestion/documents.jsp";
    public static final long MAX_UPLOAD_BYTES = 10L * 1024L * 1024L;
    private static final Set<String> CATEGORIES = Set.of("PHOTO", "BAIL_SIGNE", "DIAGNOSTIC");
    private static final Set<String> ALLOWED_MIME = Set.of("application/pdf", "image/jpeg", "image/png");

    @EJB
    private DocumentBienService documentService;

    @EJB
    private PrivateDocumentService privateDownloadService;

    @EJB
    private UiReferenceService references;

    public PropertyDocumentsServlet() {
    }

    public PropertyDocumentsServlet(DocumentBienService documentService, PrivateDocumentService privateDownloadService) {
        this.documentService = documentService;
        this.privateDownloadService = privateDownloadService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        String path = request.getPathInfo();

        if (path != null && !path.isBlank() && !"/".equals(path)) {
            handlePrivateDownload(request, response, path);
            return;
        }

        Map<String, String> errors = new LinkedHashMap<>();
        Long bienId = FormInputs.longId("bienId", request.getParameter("bienId"), true, errors);
        if (!errors.isEmpty() || bienId == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("fieldErrors", errors);
            request.setAttribute("hasValidationError", Boolean.TRUE);
            request.setAttribute("documents", List.of());
            request.setAttribute("formValues", Map.of());
            request.getRequestDispatcher(VIEW_DOCUMENTS).forward(request, response);
            return;
        }

        try {
            List<DocumentBienDto> docs = documentService.listForProperty(bienId);
            request.setAttribute("bienId", bienId);
            if (references != null) request.setAttribute("propertyLabel", references.propertyLabel(bienId));
            request.setAttribute("documents", docs);
            request.setAttribute("formValues", Map.of("bienId", bienId.toString(), "categorie", "PHOTO"));
            request.setAttribute("fieldErrors", Map.of());
            request.getRequestDispatcher(VIEW_DOCUMENTS).forward(request, response);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String bienIdRaw = capture(values, "bienId", request.getParameter("bienId"));
        String categorieRaw = capture(values, "categorie", request.getParameter("categorie"));
        String expirationRaw = capture(values, "dateExpiration", request.getParameter("dateExpiration"));

        Long bienId = FormInputs.longId("bienId", bienIdRaw, true, errors);
        String category = normalizeCategory(categorieRaw, errors);
        LocalDate expiration = FormInputs.localDate("dateExpiration", expirationRaw, false, errors);

        if ("DIAGNOSTIC".equals(category) && expiration == null && !errors.containsKey("dateExpiration")) {
            errors.put("dateExpiration", "doc.error.diagnostic_expiration");
        }
        if (category != null && !"DIAGNOSTIC".equals(category) && expiration != null) {
            errors.put("dateExpiration", "doc.error.expiration_diagnostic_only");
        }

        Part filePart = null;
        try {
            filePart = request.getPart("fichier");
        } catch (IllegalStateException ex) {
            errors.put("fichier", "doc.error.size_exceeded");
        }

        String originalName = null;
        String mimeType = null;
        if (filePart == null || filePart.getSize() <= 0) {
            if (!errors.containsKey("fichier")) {
                errors.put("fichier", "form.error.required");
            }
        } else if (filePart.getSize() > MAX_UPLOAD_BYTES) {
            errors.put("fichier", "doc.error.size_exceeded");
        } else {
            originalName = sanitizeFileName(filePart.getSubmittedFileName());
            mimeType = normalizeMime(filePart.getContentType());
            if (mimeType == null || !ALLOWED_MIME.contains(mimeType)) {
                errors.put("fichier", "doc.error.mime_not_allowed");
            } else if ("PHOTO".equals(category) && !mimeType.startsWith("image/")) {
                errors.put("fichier", "doc.error.category_mismatch");
            } else if ("BAIL_SIGNE".equals(category) && !"application/pdf".equals(mimeType)) {
                errors.put("fichier", "doc.error.category_mismatch");
            }
        }

        if (!errors.isEmpty() || bienId == null || filePart == null) {
            forwardUploadError(request, response, bienId, values, errors, null);
            return;
        }

        try (InputStream in = filePart.getInputStream()) {
            DocumentBienDto saved = documentService.upload(bienId, in, originalName, mimeType, category, expiration);
            FlashMessages.success(request, "doc.flash.uploaded", saved.nomOriginal());
            response.sendRedirect(request.getContextPath() + "/gestion/documents?bienId=" + bienId);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardUploadError(request, response, bienId, values, errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handlePrivateDownload(HttpServletRequest request, HttpServletResponse response, String path)
            throws ServletException, IOException {
        try {
            DownloadDto dto = resolveDownload(path);
            if (dto == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            writeDownloadResponse(response, dto);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private DownloadDto resolveDownload(String path) {
        if (path.matches("/\\d+/telechargement")) {
            long docId = Long.parseLong(path.substring(1, path.indexOf("/telechargement")));
            return privateDownloadService.propertyDocument(docId);
        }
        if (path.matches("/baux/\\d+/pdf")) {
            String num = path.substring("/baux/".length(), path.indexOf("/pdf"));
            return privateDownloadService.leasePdf(Long.parseLong(num));
        }
        if (path.matches("/edl/\\d+/pdf")) {
            String num = path.substring("/edl/".length(), path.indexOf("/pdf"));
            return privateDownloadService.inspectionPdf(Long.parseLong(num));
        }
        return null;
    }

    public static void writeDownloadResponse(HttpServletResponse response, DownloadDto dto) throws IOException {
        String safeFile = sanitizeFileName(dto.fileName());
        String encodedFile = URLEncoder.encode(safeFile, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType(dto.mimeType());
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Cache-Control", "private, no-store");
        response.setHeader(
                "Content-Disposition",
                "attachment; filename=\"" + safeFile + "\"; filename*=UTF-8''" + encodedFile
        );
        byte[] content = dto.content() == null ? new byte[0] : dto.content();
        response.setContentLength(content.length);
        response.getOutputStream().write(content);
    }

    private void forwardUploadError(HttpServletRequest request, HttpServletResponse response,
                                    Long bienId, Map<String, String> values,
                                    Map<String, String> errors, String detail)
            throws ServletException, IOException {
        List<DocumentBienDto> docs = List.of();
        if (bienId != null) {
            try {
                docs = documentService.listForProperty(bienId);
            } catch (RuntimeException ex) {
                WebErrorSupport.handle(request, response, ex);
                return;
            }
        }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        request.setAttribute("bienId", bienId);
        if (bienId != null && references != null) request.setAttribute("propertyLabel", references.propertyLabel(bienId));
        request.setAttribute("documents", docs);
        request.setAttribute("formValues", values);
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasValidationError", Boolean.TRUE);
        if (detail != null && !detail.isBlank()) {
            request.setAttribute("formErrorDetail", detail);
        }
        request.getRequestDispatcher(VIEW_DOCUMENTS).forward(request, response);
    }

    private static String normalizeCategory(String raw, Map<String, String> errors) {
        String trimmed = FormInputs.trimToNull(raw);
        if (trimmed == null) {
            errors.put("categorie", "form.error.required");
            return null;
        }
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (!CATEGORIES.contains(upper)) {
            errors.put("categorie", "doc.error.invalid_category");
            return null;
        }
        return upper;
    }

    private static String normalizeMime(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String base = raw.split(";")[0].trim().toLowerCase(Locale.ROOT);
        if ("image/jpg".equals(base)) {
            return "image/jpeg";
        }
        return base;
    }

    static String sanitizeFileName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "document";
        }
        String normalized = raw.replace('\\', '/');
        String base = normalized.substring(normalized.lastIndexOf('/') + 1)
                .replace('\r', '_')
                .replace('\n', '_')
                .replace('"', '_')
                .trim();
        return base.isEmpty() ? "document" : base;
    }

    private static String capture(Map<String, String> values, String key, String raw) {
        String safe = raw == null ? "" : raw.trim();
        values.put(key, safe);
        return raw;
    }
}
