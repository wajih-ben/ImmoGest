<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="tech.page.title" var="pageTitle" />

<ui:layout title="${pageTitle}" page="technicien">
    <section class="space-y-6">
        <div>
            <h1 class="text-2xl font-medium tracking-tight text-ink">
                <fmt:message key="tech.page.title" />
            </h1>
            <p class="mt-1 text-sm text-ink-secondary">
                <fmt:message key="tech.page.subtitle" />
            </p>
        </div>

        <article class="ig-card p-6 space-y-4">
            <h2 class="text-base font-medium text-ink">
                <fmt:message key="tech.interventions.heading" />
            </h2>
            <c:choose>
                <c:when test="${!interventions.available()}">
                    <p class="rounded-lg border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-900">
                        <fmt:message key="portal.e3.unavailable" />
                    </p>
                </c:when>
                <c:when test="${empty interventions.items()}">
                    <p class="text-sm text-ink-secondary"><fmt:message key="tech.interventions.empty" /></p>
                </c:when>
                <c:otherwise>
                    <div class="overflow-x-auto">
                        <table class="min-w-full divide-y divide-line text-sm">
                            <thead class="bg-raised text-left text-xs font-medium text-ink-secondary">
                            <tr>
                                <th class="px-3 py-2">#</th>
                                <th class="px-3 py-2"><fmt:message key="portal.col.property_id" /></th>
                                <th class="px-3 py-2"><fmt:message key="tech.col.incident_id" /></th>
                                <th class="px-3 py-2"><fmt:message key="portal.col.description" /></th>
                                <th class="px-3 py-2"><fmt:message key="portal.col.status" /></th>
                                <th class="px-3 py-2"><fmt:message key="portal.col.date" /></th>
                            </tr>
                            </thead>
                            <tbody class="divide-y divide-line">
                            <c:forEach var="item" items="${interventions.items()}">
                                <tr>
                                    <td class="px-3 py-2 ig-ref"><c:out value="${item.id()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${item.bienId()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${item.incidentId()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${item.description()}" /></td>
                                    <td class="px-3 py-2"><ui:badge value="${item.statut()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${item.datePlanifiee()}" /></td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:otherwise>
            </c:choose>
        </article>

        <article class="ig-card p-6 space-y-4">
            <h2 class="text-base font-medium text-ink">
                <fmt:message key="tech.incidents.heading" />
            </h2>
            <c:choose>
                <c:when test="${!incidents.available()}">
                    <p class="rounded-lg border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-900">
                        <fmt:message key="portal.e3.unavailable" />
                    </p>
                </c:when>
                <c:when test="${empty incidents.items()}">
                    <p class="text-sm text-ink-secondary"><fmt:message key="tech.incidents.empty" /></p>
                </c:when>
                <c:otherwise>
                    <div class="overflow-x-auto">
                        <table class="min-w-full divide-y divide-line text-sm">
                            <thead class="bg-raised text-left text-xs font-medium text-ink-secondary">
                            <tr>
                                <th class="px-3 py-2">#</th>
                                <th class="px-3 py-2"><fmt:message key="portal.col.property_id" /></th>
                                <th class="px-3 py-2"><fmt:message key="tech.col.severity" /></th>
                                <th class="px-3 py-2"><fmt:message key="portal.col.status" /></th>
                                <th class="px-3 py-2"><fmt:message key="portal.col.description" /></th>
                            </tr>
                            </thead>
                            <tbody class="divide-y divide-line">
                            <c:forEach var="inc" items="${incidents.items()}">
                                <tr>
                                    <td class="px-3 py-2 ig-ref"><c:out value="${inc.id()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${inc.bienId()}" /></td>
                                    <td class="px-3 py-2"><ui:badge value="${inc.gravite()}" /></td>
                                    <td class="px-3 py-2"><ui:badge value="${inc.statut()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${inc.description()}" /></td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:otherwise>
            </c:choose>
        </article>
    </section>
</ui:layout>
