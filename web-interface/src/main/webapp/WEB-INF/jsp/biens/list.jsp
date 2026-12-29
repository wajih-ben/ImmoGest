<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="biens.title" var="pageTitle" />
<fmt:message key="biens.results.region" var="resultsRegionLabel" />
<fmt:message key="biens.filter.ville" var="lblVille" />
<fmt:message key="biens.filter.ville.placeholder" var="phVille" />
<fmt:message key="biens.filter.quartier" var="lblQuartier" />
<fmt:message key="biens.filter.quartier.placeholder" var="phQuartier" />
<fmt:message key="biens.filter.type" var="lblType" />
<fmt:message key="biens.filter.type.placeholder" var="phType" />
<fmt:message key="biens.filter.type.help" var="helpType" />
<fmt:message key="biens.filter.surface_min" var="lblSurfaceMin" />
<fmt:message key="biens.filter.surface_max" var="lblSurfaceMax" />
<fmt:message key="biens.filter.loyer_min" var="lblLoyerMin" />
<fmt:message key="biens.filter.loyer_max" var="lblLoyerMax" />
<fmt:message key="biens.empty.title" var="emptyTitle" />
<fmt:message key="biens.empty.description" var="emptyDesc" />
<fmt:message key="biens.status.available" var="statusAvailable" />

<c:if test="${not empty fieldErrors['ville']}"><fmt:message key="${fieldErrors['ville']}" var="errVille" /></c:if>
<c:if test="${not empty fieldErrors['quartier']}"><fmt:message key="${fieldErrors['quartier']}" var="errQuartier" /></c:if>
<c:if test="${not empty fieldErrors['type']}"><fmt:message key="${fieldErrors['type']}" var="errType" /></c:if>
<c:if test="${not empty fieldErrors['surfaceMin']}"><fmt:message key="${fieldErrors['surfaceMin']}" var="errSurfaceMin" /></c:if>
<c:if test="${not empty fieldErrors['surfaceMax']}"><fmt:message key="${fieldErrors['surfaceMax']}" var="errSurfaceMax" /></c:if>
<c:if test="${not empty fieldErrors['loyerMin']}"><fmt:message key="${fieldErrors['loyerMin']}" var="errLoyerMin" /></c:if>
<c:if test="${not empty fieldErrors['loyerMax']}"><fmt:message key="${fieldErrors['loyerMax']}" var="errLoyerMax" /></c:if>

<ui:layout title="${pageTitle}" page="catalog">
    <section>
        <c:if test="${hasValidationError}">
            <div role="alert" class="mt-6 rounded-lg border border-rose-300 bg-rose-50 px-4 py-3 text-sm text-rose-900">
                <fmt:message key="biens.error.banner" />
                <c:if test="${not empty fieldErrors['pageSize'] || not empty fieldErrors['page']}"><span class="mt-1 block text-xs"><fmt:message key="biens.error.invalid_pagination" /></span></c:if>
            </div>
        </c:if>
        <div class="ig-catalog-layout">
            <aside class="ig-catalog-sidebar" aria-labelledby="catalog-title">
                <div class="ig-catalog-heading"><h1 id="catalog-title"><fmt:message key="biens.title" /></h1><p><fmt:message key="biens.sidebar.subtitle" /></p></div>
            <form id="property-search" method="get" action="${ctx}/biens" aria-labelledby="filter-heading" class="ig-search-filters">
                <h2 id="filter-heading"><fmt:message key="biens.filter.heading" /></h2>
                <div class="ig-filter-fields">
                    <ui:field id="filter-ville" name="ville" label="${lblVille}" value="${filters['ville']}" placeholder="${phVille}" error="${errVille}" />
                    <ui:field id="filter-quartier" name="quartier" label="${lblQuartier}" value="${filters['quartier']}" placeholder="${phQuartier}" error="${errQuartier}" />
                    <ui:field id="filter-type" name="type" label="${lblType}" value="${filters['type']}" placeholder="${phType}" helpText="${helpType}" error="${errType}" />
                    <div class="ig-filter-pair">
                        <ui:field id="filter-surface-min" name="surfaceMin" label="${lblSurfaceMin}" value="${filters['surfaceMin']}" placeholder="20" error="${errSurfaceMin}" />
                        <ui:field id="filter-surface-max" name="surfaceMax" label="${lblSurfaceMax}" value="${filters['surfaceMax']}" placeholder="120" error="${errSurfaceMax}" />
                    </div>
                    <div class="ig-filter-pair">
                        <ui:field id="filter-loyer-min" name="loyerMin" label="${lblLoyerMin}" value="${filters['loyerMin']}" placeholder="2000" error="${errLoyerMin}" />
                        <ui:field id="filter-loyer-max" name="loyerMax" label="${lblLoyerMax}" value="${filters['loyerMax']}" placeholder="8000" error="${errLoyerMax}" />
                    </div>
                </div>
                <input type="hidden" name="page" value="0" />
                <div class="ig-filter-actions"><button type="submit" class="ig-btn-primary"><fmt:message key="biens.filter.submit" /></button><a href="${ctx}/biens"><fmt:message key="biens.filter.reset" /></a></div>
            </form>
            </aside>
            <div class="ig-catalog-results" tabindex="0" role="region" aria-label="${resultsRegionLabel}">
                <form method="get" action="${ctx}/biens" class="mb-5 rounded-xl border border-line bg-card p-3.5 shadow-xs">
                    <label for="ai-search-q" class="block text-xs font-medium text-ink-secondary mb-1.5">
                        <fmt:message key="biens.ai.heading" />
                    </label>
                    <div class="flex flex-col sm:flex-row gap-2">
                        <fmt:message key="biens.ai.placeholder" var="aiPlaceholder" />
                        <input id="ai-search-q" type="search" name="q" value="${fn:escapeXml(aiQuery)}"
                               maxlength="300" placeholder="${fn:escapeXml(aiPlaceholder)}"
                               class="flex-1 rounded-lg border border-line bg-paper px-3 py-2 text-sm text-ink focus:border-accent" />
                        <button type="submit" class="ig-btn-primary shrink-0">
                            <fmt:message key="biens.ai.submit" />
                        </button>
                    </div>
                    <c:if test="${not empty aiSource}">
                        <p class="mt-2 text-xs text-ink-secondary">
                            <c:choose>
                                <c:when test="${aiSource == 'openai'}"><fmt:message key="biens.ai.badge_openai" /></c:when>
                                <c:when test="${aiSource == 'nvidia'}"><fmt:message key="biens.ai.badge_nvidia" /></c:when>
                                <c:otherwise><fmt:message key="biens.ai.badge_fallback" /></c:otherwise>
                            </c:choose>
                        </p>
                    </c:if>
                </form>
                <div class="ig-results-toolbar">
                    <p><fmt:message key="biens.results.count"><fmt:param value="${searchResult.total()}" /></fmt:message></p>
                    <div class="ig-page-size"><label for="filter-page-size"><fmt:message key="biens.filter.page_size" /></label>
                        <select id="filter-page-size" name="pageSize" form="property-search" data-search-page-size>
                            <option value="10" <c:if test="${filters['pageSize'] == '10'}">selected="selected"</c:if>>10</option>
                            <option value="20" <c:if test="${empty filters['pageSize'] || filters['pageSize'] == '20'}">selected="selected"</c:if>>20</option>
                            <option value="50" <c:if test="${filters['pageSize'] == '50'}">selected="selected"</c:if>>50</option>
                            <option value="100" <c:if test="${filters['pageSize'] == '100'}">selected="selected"</c:if>>100</option>
                        </select>
                    </div>
                </div>
        <c:choose>
            <c:when test="${empty searchResult.items()}">
                <div class="ig-catalog-empty">
                    <svg class="ig-doorway" viewBox="0 0 144 180" fill="none" stroke="currentColor" stroke-width="1" aria-hidden="true"><path d="M16 172V12h112v160M8 12h128M12 4h120M6 172h132M32 172V80a40 40 0 0 1 80 0v92M42 172V80a30 30 0 0 1 60 0v92M72 50v122M42 112h60M63 128v8m18-8v8M16 36h16m80 0h16M16 60h16m80 0h16M16 100h16m80 0h16M16 140h16m80 0h16" /></svg>
                    <h2><c:out value="${emptyTitle}" /></h2><p><c:out value="${emptyDesc}" /></p>
                    <a href="${ctx}/biens"><fmt:message key="biens.filter.reset" /></a>
                </div>
            </c:when>
            <c:otherwise>
                <ol class="ig-property-list">
                    <c:forEach var="bien" items="${searchResult.items()}" varStatus="item">
                        <c:set var="propertyKind" value="${fn:toUpperCase(bien.typeCode())}" />
                        <li>
                            <a href="${ctx}/biens/${bien.id()}" class="ig-property-card-link">
                                <article class="ig-property" aria-labelledby="property-title-${item.index}">
                                <div class="ig-property-top">
                                    <p class="ig-property-reference"><c:out value="${bien.reference()}" /></p>
                                    <p class="ig-property-status"><span aria-hidden="true"></span><c:out value="${statusAvailable}" /></p>
                                </div>
                                <div class="ig-property-identity">
                                    <svg class="ig-property-mark" viewBox="0 0 48 56" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                                        <c:choose>
                                            <c:when test="${propertyKind == 'MAISON' || propertyKind == 'VILLA'}"><path d="m5 24 19-16 19 16M10 20v30h28V20M19 50V34h10v16M15 26h4m10 0h4M5 50h38" /></c:when>
                                            <c:when test="${propertyKind == 'LOCAL' || propertyKind == 'LOCAL_COMMERCIAL'}"><path d="M7 50V24h34v26M5 24l4-14h30l4 14M15 10l-2 14m11-14v14m9-14 2 14M7 24q4 6 8 0 4 6 9 0 4 6 9 0 4 6 8 0M13 50V34h12v16m5-16h6v8h-6M5 50h38" /></c:when>
                                            <c:otherwise><path d="M10 50V8h28v42M6 50h36M17 16h3m8 0h3M17 24h3m8 0h3M17 32h3m8 0h3M20 50V40h8v10" /></c:otherwise>
                                        </c:choose>
                                    </svg>
                                    <div>
                                        <p class="ig-property-type"><c:choose>
                                            <c:when test="${propertyKind == 'APPARTEMENT'}"><fmt:message key="biens.kind.apartment" /></c:when>
                                            <c:when test="${propertyKind == 'MAISON'}"><fmt:message key="biens.kind.house" /></c:when>
                                            <c:when test="${propertyKind == 'VILLA'}"><fmt:message key="biens.kind.villa" /></c:when>
                                            <c:when test="${propertyKind == 'LOCAL' || propertyKind == 'LOCAL_COMMERCIAL'}"><fmt:message key="biens.kind.commercial" /></c:when>
                                            <c:otherwise><c:out value="${not empty bien.typeCode() ? bien.typeCode() : '-'}" /></c:otherwise>
                                        </c:choose></p>
                                        <h2 id="property-title-${item.index}"><c:out value="${bien.ville()}" /></h2>
                                        <c:if test="${not empty bien.quartier()}"><p class="ig-property-neighborhood"><c:out value="${bien.quartier()}" /></p></c:if>
                                    </div>
                                </div>
                                <div class="ig-property-bottom">
                                    <dl class="ig-property-measures">
                                        <div><dt><fmt:message key="biens.col.surface" /></dt><dd><fmt:formatNumber value="${bien.surface()}" minFractionDigits="0" maxFractionDigits="2" groupingUsed="true" /> <span><fmt:message key="biens.unit.sqm" /></span></dd></div>
                                        <div><dt><fmt:message key="biens.col.rooms" /></dt><dd><c:out value="${bien.nbPieces()}" /></dd></div>
                                    </dl>
                                    <dl class="ig-property-rent">
                                        <dt><fmt:message key="biens.col.rent" /></dt>
                                        <dd class="ig-property-price"><fmt:formatNumber value="${bien.loyerBase()}" minFractionDigits="0" maxFractionDigits="2" groupingUsed="true" /> <span><fmt:message key="biens.unit.currency" /></span></dd>
                                        <dt class="ig-property-charges-label"><fmt:message key="biens.col.charges" /></dt>
                                        <dd class="ig-property-charges"><fmt:formatNumber value="${bien.charges()}" minFractionDigits="0" maxFractionDigits="2" groupingUsed="true" /> <fmt:message key="biens.unit.currency" /></dd>
                                    </dl>
                                </div>
                            </article>
                            </a>
                        </li>
                    </c:forEach>
                </ol>
                <ui:pagination baseUrl="${paginationBaseUrl}" page="${searchResult.page()}" pageSize="${searchResult.pageSize()}" total="${searchResult.total()}" />
            </c:otherwise>
        </c:choose>
            </div>
        </div>
        <p class="ig-catalog-notice"><fmt:message key="biens.public_notice" /></p>
    </section>
</ui:layout>
