<%@ tag description="Badge de statut metier avec texte explicite et classes Tailwind completes" pageEncoding="UTF-8" %>
<%@ attribute name="status" required="true" type="java.lang.String" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<c:choose>
    <c:when test="${status == 'DISPONIBLE' || status == 'ACTIF' || status == 'SOUMISE' || status == 'ACCEPTEE' || status == 'RETENUE' || status == 'LOUE' || status == 'CONFIRMEE' || status == 'TERMINEE' || status == 'NEUF' || status == 'BON'}">
        <c:set var="badgeClasses" value="border-emerald-200 bg-emerald-50 text-emerald-800" />
    </c:when>
    <c:when test="${status == 'RESERVE' || status == 'PLANIFIEE' || status == 'EN_ATTENTE_SIGNATURE' || status == 'LISTE_ATTENTE' || status == 'BROUILLON' || status == 'USAGE'}">
        <c:set var="badgeClasses" value="border-amber-200 bg-amber-50 text-amber-900" />
    </c:when>
    <c:when test="${status == 'BLOQUEE_SOLVABILITE' || status == 'ANNULEE' || status == 'REFUSEE' || status == 'EXPIREE' || status == 'RESILIE' || status == 'ARCHIVE' || status == 'DEGRADE' || status == 'INACTIF'}">
        <c:set var="badgeClasses" value="border-rose-200 bg-rose-50 text-rose-800" />
    </c:when>
    <c:otherwise>
        <c:set var="badgeClasses" value="border-line bg-raised text-ink" />
    </c:otherwise>
</c:choose>

<span class="inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${badgeClasses}">
    <c:out value="${status}" />
</span>
