package com.immogest.web;

import com.immogest.core.dto.OwnerMandateDetailsDto;
import com.immogest.core.dto.OwnerPageDto;
import com.immogest.core.dto.OwnerPortfolioCreateRequest;
import com.immogest.core.dto.OwnerPortfolioCreatedDto;
import com.immogest.core.dto.OwnerSummaryDto;
import com.immogest.core.dto.PropertyTypeDto;
import com.immogest.core.ejb.OwnerMandateService;
import com.immogest.core.ejb.PropertyTypeCache;
import com.immogest.web.servlet.OwnerMandatesServlet;
import com.immogest.web.servlet.OwnerPortfolioServlet;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OwnerPortfolioAndMandatesServletTest {

    @Test
    void atomicOwnerAndFirstPropertyPostRedirectsToNewPropertyOnSuccess() throws Exception {
        OwnerMandateService service = mock(OwnerMandateService.class);
        PropertyTypeCache cache = mock(PropertyTypeCache.class);
        when(service.createOwnerWithFirstProperty(any()))
                .thenReturn(new OwnerPortfolioCreatedDto(10L, 11L, 42L));

        OwnerPortfolioServlet servlet = new OwnerPortfolioServlet(service, cache);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getServletPath()).thenReturn("/gestion/proprietaires/nouveau");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);

        when(req.getParameter("nom")).thenReturn("Amrani");
        when(req.getParameter("prenom")).thenReturn("Salma");
        when(req.getParameter("email")).thenReturn("salma@example.test");
        when(req.getParameter("mandatReference")).thenReturn("MAND-42");
        when(req.getParameter("tauxHonoraires")).thenReturn("8.50");
        when(req.getParameter("dateDebut")).thenReturn("2026-01-01");
        when(req.getParameter("dateFin")).thenReturn("2027-01-01");
        when(req.getParameter("reference")).thenReturn("APT-42");
        when(req.getParameter("type")).thenReturn("APPARTEMENT");
        when(req.getParameter("rue")).thenReturn("1 rue Exemple");
        when(req.getParameter("ville")).thenReturn("Meknes");
        when(req.getParameter("surface")).thenReturn("58.50");
        when(req.getParameter("nbPieces")).thenReturn("2");
        when(req.getParameter("loyerBase")).thenReturn("4000.00");
        when(req.getParameter("charges")).thenReturn("150.00");
        when(req.getParameter("etage")).thenReturn("2");
        when(req.getParameter("ascenseur")).thenReturn("true");

        servlet.service(req, res);

        ArgumentCaptor<OwnerPortfolioCreateRequest> captor = ArgumentCaptor.forClass(OwnerPortfolioCreateRequest.class);
        verify(service).createOwnerWithFirstProperty(captor.capture());
        assertNull(captor.getValue().firstProperty().proprietaireId());
        assertNull(captor.getValue().firstProperty().mandatId());
        assertEquals("APPARTEMENT", captor.getValue().firstProperty().type());
        assertEquals(2, captor.getValue().firstProperty().etage());
        assertEquals(Boolean.TRUE, captor.getValue().firstProperty().ascenseur());
        assertEquals(new BigDecimal("8.50"), captor.getValue().owner().tauxHonoraires());
        verify(res).sendRedirect("/immogest/gestion/biens/42");
    }

    @Test
    void atomicCreationRejectsInvalidMandateDatesWithoutCallingEjb() throws Exception {
        OwnerMandateService service = mock(OwnerMandateService.class);
        PropertyTypeCache cache = mock(PropertyTypeCache.class);
        when(cache.list()).thenReturn(List.of(new PropertyTypeDto(1L, "T2", "Appartement T2")));

        OwnerPortfolioServlet servlet = new OwnerPortfolioServlet(service, cache);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getServletPath()).thenReturn("/gestion/proprietaires/nouveau");
        when(req.getParameter("nom")).thenReturn("Amrani");
        when(req.getParameter("prenom")).thenReturn("Salma");
        when(req.getParameter("email")).thenReturn("bad-email");
        when(req.getParameter("mandatReference")).thenReturn("MAND-42");
        when(req.getParameter("tauxHonoraires")).thenReturn("105");
        when(req.getParameter("dateDebut")).thenReturn("2027-01-01");
        when(req.getParameter("dateFin")).thenReturn("2026-01-01");
        when(req.getParameter("reference")).thenReturn("APT-42");
        when(req.getParameter("type")).thenReturn("APPARTEMENT");
        when(req.getParameter("rue")).thenReturn("1 rue");
        when(req.getParameter("ville")).thenReturn("Meknes");
        when(req.getParameter("surface")).thenReturn("50");
        when(req.getParameter("nbPieces")).thenReturn("2");
        when(req.getParameter("loyerBase")).thenReturn("3000");
        when(req.getRequestDispatcher(OwnerPortfolioServlet.VIEW_NEW)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(service, never()).createOwnerWithFirstProperty(any());
        verify(res).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verify(req).setAttribute(eq("fieldErrors"), argThat((Map<?, ?> errors) ->
                errors.containsKey("email")
                        && errors.containsKey("tauxHonoraires")
                        && errors.containsKey("dateFin")));
        verify(dispatcher).forward(req, res);
    }

    @Test
    void listsPortfolioOwnersAndLoadsMandates() throws Exception {
        OwnerMandateService service = mock(OwnerMandateService.class);
        PropertyTypeCache cache = mock(PropertyTypeCache.class);
        when(service.listOwners(0, 20)).thenReturn(new OwnerPageDto(
                List.of(new OwnerSummaryDto(10L, "Amrani", "Salma", "salma@example.test")), 1L, 0, 20));

        OwnerPortfolioServlet listServlet = new OwnerPortfolioServlet(service, cache);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getServletPath()).thenReturn("/gestion/proprietaires");
        when(req.getRequestDispatcher(OwnerPortfolioServlet.VIEW_LIST)).thenReturn(dispatcher);

        listServlet.service(req, res);

        verify(req).setAttribute(eq("ownerPage"), argThat((OwnerPageDto p) -> p.total() == 1L));
        verify(dispatcher).forward(req, res);

        OwnerMandatesServlet mandatesServlet = new OwnerMandatesServlet(service);
        HttpServletRequest mReq = mock(HttpServletRequest.class);
        HttpServletResponse mRes = mock(HttpServletResponse.class);
        RequestDispatcher mDisp = mock(RequestDispatcher.class);
        when(mReq.getMethod()).thenReturn("GET");
        when(mReq.getPathInfo()).thenReturn("/10/mandats");
        when(service.list(10L)).thenReturn(List.of(new OwnerMandateDetailsDto(
                10L, 11L, "Amrani", "Salma", "salma@example.test", null, "MA64...", "Meknes",
                "MAND-42", new BigDecimal("8.50"), LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), "ACTIF"
        )));
        when(mReq.getRequestDispatcher(OwnerMandatesServlet.VIEW_MANDATES)).thenReturn(mDisp);

        mandatesServlet.service(mReq, mRes);

        verify(mDisp).forward(mReq, mRes);
    }

    private static HttpSession mockSession() {
        HttpSession session = mock(HttpSession.class);
        Map<String, Object> attrs = new HashMap<>();
        doAnswer(inv -> attrs.put(inv.getArgument(0), inv.getArgument(1)))
                .when(session).setAttribute(anyString(), any());
        when(session.getAttribute(anyString())).thenAnswer(inv -> attrs.get(inv.getArgument(0)));
        return session;
    }
}
