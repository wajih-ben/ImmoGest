<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />
<fmt:message key="property.detail.title" var="pageTitle" />
<ui:layout title="${pageTitle}" page="catalog">
    <section class="mx-auto max-w-3xl space-y-6 py-8">
        <a href="${ctx}/biens" class="ig-btn-secondary"><fmt:message key="biens.title" /></a>
        <article class="ig-card space-y-6 p-6">
            <div>
                <p class="ig-ref"><c:out value="${bien.reference()}" /></p>
                <h1 class="text-2xl font-medium text-ink"><c:out value="${bien.ville()}" /><c:if test="${not empty bien.quartier()}"> — <c:out value="${bien.quartier()}" /></c:if></h1>
                <p class="text-ink-secondary"><c:out value="${bien.typeCode()}" /></p>
            </div>
            <dl class="grid grid-cols-2 gap-4 text-sm sm:grid-cols-4">
                <div><dt><fmt:message key="biens.col.surface" /></dt><dd><c:out value="${bien.surface()}" /> m²</dd></div>
                <div><dt><fmt:message key="biens.col.rooms" /></dt><dd><c:out value="${bien.nbPieces()}" /></dd></div>
                <div><dt><fmt:message key="biens.col.rent" /></dt><dd><c:out value="${bien.loyerBase()}" /> MAD</dd></div>
                <div><dt><fmt:message key="biens.col.charges" /></dt><dd><c:out value="${bien.charges()}" /> MAD</dd></div>
            </dl>
            <c:choose>
                <c:when test="${pageContext.request.isUserInRole('LOCATAIRE')}">
                    <a class="ig-btn-primary" href="${ctx}/locataire/candidature?bienId=${bien.id()}"><fmt:message key="catalog.detail.apply" /></a>
                </c:when>
                <c:when test="${pageContext.request.userPrincipal == null}">
                    <a class="ig-btn-primary" href="${ctx}/connexion"><fmt:message key="catalog.detail.signin" /></a>
                </c:when>
                <c:when test="${canManageBien}">
                    <a class="ig-btn-primary" href="${ctx}/gestion/biens/${bien.id()}"><fmt:message key="catalog.detail.manage" /></a>
                </c:when>
            </c:choose>
        </article>
    </section>
</ui:layout>
