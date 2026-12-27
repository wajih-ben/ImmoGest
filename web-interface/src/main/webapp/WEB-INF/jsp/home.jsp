<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<fmt:message key="nav.home" var="pageTitle" />
<fmt:message key="home.preview.label" var="previewLabel" />

<ui:layout title="${pageTitle}" page="home">
    <section class="ig-hero" aria-labelledby="home-title">
        <div class="ig-hero-copy">
            <p class="ig-eyebrow"><fmt:message key="home.hero.badge" /></p>
            <h1 id="home-title"><span><fmt:message key="home.hero.line1" /></span><span><fmt:message key="home.hero.line2" /></span></h1>
            <p class="ig-hero-description"><fmt:message key="home.hero.description" /></p>
            <div class="ig-hero-actions">
                <a href="${pageContext.request.contextPath}/biens" class="ig-btn-primary"><fmt:message key="home.cta.browse" /></a>
                <c:if test="${currentUser == null || !currentUser.authenticated()}">
                    <a href="${pageContext.request.contextPath}/connexion" class="ig-text-link"><fmt:message key="home.cta.login" /><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" aria-hidden="true"><path d="M4 12h16m-6-6 6 6-6 6" /></svg></a>
                </c:if>
            </div>
        </div>
        <figure class="ig-hero-visual">
            <fmt:message key="home.hero.image_alt" var="heroAlt" />
            <img src="${pageContext.request.contextPath}/assets/images/architecture-meknes.png" alt="${heroAlt}" width="1536" height="1024" fetchpriority="high" decoding="async" />
        </figure>
    </section>
    <aside class="ig-property-strip" aria-label="${previewLabel}">
        <p class="ig-strip-label"><fmt:message key="home.preview.label" /></p>
        <p class="ig-ref"><fmt:message key="home.preview.ref" /></p>
        <p class="ig-strip-place"><fmt:message key="home.preview.type" /><span><fmt:message key="home.preview.place" /></span></p>
        <p><fmt:message key="home.preview.surface" /></p>
        <p><fmt:message key="home.preview.rooms" /> <fmt:message key="biens.col.rooms" /></p>
        <p class="ig-strip-rent"><fmt:message key="home.preview.rent" /></p>
    </aside>
    <section class="ig-features">
        <article><h2><fmt:message key="home.cards.public.title" /></h2><p><fmt:message key="home.cards.public.desc" /></p></article>
        <article><h2><fmt:message key="home.cards.management.title" /></h2><p><fmt:message key="home.cards.management.desc" /></p></article>
        <article><h2><fmt:message key="home.cards.realtime.title" /></h2><p><fmt:message key="home.cards.realtime.desc" /></p></article>
    </section>
</ui:layout>
