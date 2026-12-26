package com.immogest.web;

import com.immogest.web.support.WebErrorSupport;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WebErrorAndXssComplianceTest {

    private static final Pattern SCRIPTLET_PATTERN = Pattern.compile("<%(?![@-])");
    private static final Pattern POST_FORM_PATTERN = Pattern.compile("<form\\b[^>]*method=[\"']post[\"'][^>]*>", Pattern.CASE_INSENSITIVE);

    @Test
    void mapsDomainExceptionsToExpectedHttpStatusesWithoutLeakingStackTrace() throws Exception {
        assertEquals(403, WebErrorSupport.statusFor(new SecurityException("forbidden")));
        assertEquals(404, WebErrorSupport.statusFor(new EntityNotFoundException("missing")));
        assertEquals(409, WebErrorSupport.statusFor(new OptimisticLockException("stale")));
        assertEquals(400, WebErrorSupport.statusFor(new IllegalArgumentException("bad input")));
        assertEquals(500, WebErrorSupport.statusFor(new RuntimeException("secret db detail")));

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getRequestDispatcher("/WEB-INF/jsp/error/500.jsp")).thenReturn(dispatcher);

        WebErrorSupport.handle(req, res, new RuntimeException("jdbc://internal-secret"));

        verify(res).setStatus(500);
        verify(req, never()).setAttribute(eq("errorDetail"), any());
        verify(dispatcher).forward(req, res);
    }

    @Test
    void allJspAndTagFilesHaveZeroScriptletsNoCdnAndCsrfOnPostForms() throws IOException {
        Path webInf = Path.of("src/main/webapp/WEB-INF");
        assertTrue(Files.isDirectory(webInf), "WEB-INF directory must exist");

        List<Path> templates;
        try (Stream<Path> walk = Files.walk(webInf)) {
            templates = walk.filter(p -> {
                String name = p.getFileName().toString();
                return name.endsWith(".jsp") || name.endsWith(".tag");
            }).toList();
        }
        assertFalse(templates.isEmpty(), "Expected JSP and tag files under WEB-INF");

        for (Path file : templates) {
            String content = Files.readString(file);
            Matcher scriptletMatcher = SCRIPTLET_PATTERN.matcher(content);
            assertFalse(scriptletMatcher.find(), "Java scriptlet found in " + file);
            assertFalse(content.contains("cdn.tailwindcss.com"), "CDN reference forbidden in " + file);

            Matcher formMatcher = POST_FORM_PATTERN.matcher(content);
            if (formMatcher.find()) {
                assertTrue(content.contains("name=\"_csrf\""),
                        "POST form must include _csrf token in " + file);
            }
        }
    }

    @Test
    void compiledTailwindCssExists() {
        Path css = Path.of("src/main/webapp/assets/css/app.css");
        assertTrue(Files.isRegularFile(css), "Compiled Tailwind CSS app.css must exist");
    }
}
