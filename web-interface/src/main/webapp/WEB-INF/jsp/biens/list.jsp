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

<ui:layout title="${pageTitle}">
    <section class="space-y-6">
        <div class="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
            <div>
                <h1 class="text-3xl font-medium tracking-tight text-ink">
                    <fmt:message key="biens.title" />
                </h1>
                <p class="mt-1 text-sm text-ink-secondary">
                    <fmt:message key="biens.subtitle" />
                </p>
            </div>
            <p class="text-sm text-ink-muted">
                <fmt:message key="biens.public_notice" />
            </p>
        </div>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="biens.error.banner" />
                <c:if test="${not empty fieldErrors['pageSize'] || not empty fieldErrors['page']}">
                    <span class="mt-1 block text-xs"><fmt:message key="biens.error.invalid_pagination" /></span>
                </c:if>
            </div>
        </c:if>

        <form method="get" action="${ctx}/biens" aria-labelledby="filter-heading"
              class="ig-card space-y-5 p-5 sm:p-6">
            <h2 id="filter-heading" class="text-base font-medium text-ink">
                <fmt:message key="biens.filter.heading" />
            </h2>

            <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                <ui:field id="filter-ville" name="ville" label="${lblVille}"
                          value="${filters['ville']}" placeholder="${phVille}" error="${errVille}" />

                <ui:field id="filter-quartier" name="quartier" label="${lblQuartier}"
                          value="${filters['quartier']}" placeholder="${phQuartier}" error="${errQuartier}" />

                <ui:field id="filter-type" name="type" label="${lblType}"
                          value="${filters['type']}" placeholder="${phType}" helpText="${helpType}" error="${errType}" />

                <div class="space-y-1.5">
                    <label for="filter-page-size" class="block text-sm font-medium text-ink">
                        <fmt:message key="biens.filter.page_size" />
                    </label>
                    <select id="filter-page-size" name="pageSize"
                            class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm text-ink">
                        <option value="10" <c:if test="${filters['pageSize'] == '10'}">selected="selected"</c:if>>10</option>
                        <option value="20" <c:if test="${empty filters['pageSize'] || filters['pageSize'] == '20'}">selected="selected"</c:if>>20</option>
                        <option value="50" <c:if test="${filters['pageSize'] == '50'}">selected="selected"</c:if>>50</option>
                        <option value="100" <c:if test="${filters['pageSize'] == '100'}">selected="selected"</c:if>>100</option>
                    </select>
                </div>

                <ui:field id="filter-surface-min" name="surfaceMin" label="${lblSurfaceMin}"
                          value="${filters['surfaceMin']}" placeholder="20" error="${errSurfaceMin}" />

                <ui:field id="filter-surface-max" name="surfaceMax" label="${lblSurfaceMax}"
                          value="${filters['surfaceMax']}" placeholder="120" error="${errSurfaceMax}" />

                <ui:field id="filter-loyer-min" name="loyerMin" label="${lblLoyerMin}"
                          value="${filters['loyerMin']}" placeholder="2000" error="${errLoyerMin}" />

                <ui:field id="filter-loyer-max" name="loyerMax" label="${lblLoyerMax}"
                          value="${filters['loyerMax']}" placeholder="8000" error="${errLoyerMax}" />
            </div>

            <input type="hidden" name="page" value="0" />

            <div class="flex flex-wrap items-center gap-3 pt-1">
                <button type="submit" class="ig-btn-primary">
                    <fmt:message key="biens.filter.submit" />
                </button>
                <a href="${ctx}/biens" class="ig-btn-secondary">
                    <fmt:message key="biens.filter.reset" />
                </a>
            </div>
        </form>

        <div class="flex items-center justify-between text-sm text-ink-secondary">
            <p>
                <fmt:message key="biens.results.count">
                    <fmt:param value="${searchResult.total()}" />
                </fmt:message>
            </p>
        </div>

        <c:choose>
            <c:when test="${empty searchResult.items()}">
                <ui:emptyState title="${emptyTitle}" description="${emptyDesc}">
                    <a href="${ctx}/biens" class="ig-btn-secondary">
                        <fmt:message key="biens.filter.reset" />
                    </a>
                </ui:emptyState>
            </c:when>
            <c:otherwise>
                <div class="grid grid-cols-1 gap-4 md:hidden">
                    <c:forEach var="bien" items="${searchResult.items()}">
                        <article class="ig-card space-y-3 p-5">
                            <div class="flex items-start justify-between gap-3">
                                <div>
                                    <p class="text-sm text-ink-muted">
                                        <c:out value="${not empty bien.typeCode() ? bien.typeCode() : '-'}" />
                                    </p>
                                    <h3 class="ig-ref mt-1 text-sm text-ink">
                                        <c:out value="${bien.reference()}" />
                                    </h3>
                                </div>
                                <span class="text-sm text-ink-secondary"><c:out value="${statusAvailable}" /></span>
                            </div>
                            <p class="text-sm text-ink-secondary">
                                <c:out value="${bien.ville()}" />
                                <c:if test="${not empty bien.quartier()}">
                                    — <c:out value="${bien.quartier()}" />
                                </c:if>
                            </p>
                            <dl class="grid grid-cols-2 gap-2 border-t border-line pt-3 text-xs text-ink-secondary">
                                <div>
                                    <dt class="text-ink-muted"><fmt:message key="biens.col.surface" /></dt>
                                    <dd class="font-medium tabular-nums text-ink"><c:out value="${bien.surface()}" /> <fmt:message key="biens.unit.sqm" /></dd>
                                </div>
                                <div>
                                    <dt class="text-ink-muted"><fmt:message key="biens.col.rooms" /></dt>
                                    <dd class="font-medium tabular-nums text-ink"><c:out value="${bien.nbPieces()}" /></dd>
                                </div>
                                <div>
                                    <dt class="text-ink-muted"><fmt:message key="biens.col.rent" /></dt>
                                    <dd class="font-medium tabular-nums text-ink"><c:out value="${bien.loyerBase()}" /> <fmt:message key="biens.unit.currency" /></dd>
                                </div>
                                <div>
                                    <dt class="text-ink-muted"><fmt:message key="biens.col.charges" /></dt>
                                    <dd class="font-medium tabular-nums text-ink"><c:out value="${bien.charges()}" /> <fmt:message key="biens.unit.currency" /></dd>
                                </div>
                            </dl>
                        </article>
                    </c:forEach>
                </div>

                <div class="hidden overflow-x-auto rounded-2xl border border-line bg-card md:block">
                    <table class="min-w-full divide-y divide-line text-left text-sm">
                        <thead class="bg-raised text-sm text-ink-secondary">
                        <tr>
                            <th scope="col" class="px-4 py-3 font-medium"><fmt:message key="biens.col.reference" /></th>
                            <th scope="col" class="px-4 py-3 font-medium"><fmt:message key="biens.col.type" /></th>
                            <th scope="col" class="px-4 py-3 font-medium"><fmt:message key="biens.col.location" /></th>
                            <th scope="col" class="px-4 py-3 font-medium"><fmt:message key="biens.col.surface" /></th>
                            <th scope="col" class="px-4 py-3 font-medium"><fmt:message key="biens.col.rooms" /></th>
                            <th scope="col" class="px-4 py-3 font-medium"><fmt:message key="biens.col.rent" /></th>
                            <th scope="col" class="px-4 py-3 font-medium"><fmt:message key="biens.col.charges" /></th>
                            <th scope="col" class="px-4 py-3 font-medium"><fmt:message key="biens.col.status" /></th>
                        </tr>
                        </thead>
                        <tbody class="divide-y divide-line bg-card">
                        <c:forEach var="bien" items="${searchResult.items()}">
                            <tr class="hover:bg-raised">
                                <td class="ig-ref px-4 py-3 text-ink">
                                    <c:out value="${bien.reference()}" />
                                </td>
                                <td class="px-4 py-3 text-ink-secondary">
                                    <c:out value="${not empty bien.typeCode() ? bien.typeCode() : '-'}" />
                                </td>
                                <td class="px-4 py-3 text-ink-secondary">
                                    <c:out value="${bien.ville()}" />
                                    <c:if test="${not empty bien.quartier()}">
                                        <span class="text-ink-muted">&bull;</span> <c:out value="${bien.quartier()}" />
                                    </c:if>
                                </td>
                                <td class="px-4 py-3 tabular-nums text-ink-secondary">
                                    <c:out value="${bien.surface()}" /> <fmt:message key="biens.unit.sqm" />
                                </td>
                                <td class="px-4 py-3 tabular-nums text-ink-secondary">
                                    <c:out value="${bien.nbPieces()}" />
                                </td>
                                <td class="px-4 py-3 font-medium tabular-nums text-ink">
                                    <c:out value="${bien.loyerBase()}" /> <fmt:message key="biens.unit.currency" />
                                </td>
                                <td class="px-4 py-3 tabular-nums text-ink-secondary">
                                    <c:out value="${bien.charges()}" /> <fmt:message key="biens.unit.currency" />
                                </td>
                                <td class="px-4 py-3 text-ink-secondary">
                                    <c:out value="${statusAvailable}" />
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>

                <ui:pagination baseUrl="${paginationBaseUrl}"
                               page="${searchResult.page()}"
                               pageSize="${searchResult.pageSize()}"
                               total="${searchResult.total()}" />
            </c:otherwise>
        </c:choose>
    </section>
</ui:layout>
