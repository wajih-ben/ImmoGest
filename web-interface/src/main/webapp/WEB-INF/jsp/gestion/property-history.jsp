<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="history.page.title" var="pageTitle" />
<fmt:message key="history.empty.title" var="emptyTitle" />
<fmt:message key="history.empty.desc" var="emptyDesc" />

<ui:layout title="${pageTitle} #${bienId}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
                <h1 class="text-2xl font-medium tracking-tight text-ink">
                    <fmt:message key="history.page.title" /> <c:if test="${bienId != null}">#<c:out value="${bienId}" /></c:if>
                </h1>
                <p class="mt-1 text-sm text-ink-secondary">
                    <c:choose>
                        <c:when test="${historyScope == 'FULL_E3'}"><fmt:message key="history.scope.full" /></c:when>
                        <c:otherwise><fmt:message key="history.scope.core" /></c:otherwise>
                    </c:choose>
                </p>
            </div>
            <div class="flex flex-wrap gap-2">
                <c:if test="${bienId != null}">
                    <c:choose>
                        <c:when test="${includeE3}">
                            <a href="${ctx}/gestion/historique?bienId=${bienId}"
                               class="ig-btn-secondary-sm">
                                <fmt:message key="history.scope.core" />
                            </a>
                        </c:when>
                        <c:otherwise>
                            <a href="${ctx}/gestion/historique?bienId=${bienId}&amp;includeE3=true&amp;limit=${limit}"
                               class="ig-btn-primary-sm">
                                <fmt:message key="history.toggle_e3" />
                            </a>
                        </c:otherwise>
                    </c:choose>
                    <a href="${ctx}/gestion/biens/${bienId}"
                       class="ig-btn-secondary-sm">
                        <fmt:message key="property.detail.title" />
                    </a>
                </c:if>
            </div>
        </div>

        <c:if test="${e3Unavailable}">
            <div role="alert" class="rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm font-medium text-amber-900">
                <fmt:message key="history.e3_unavailable" />
            </div>
        </c:if>

        <c:if test="${e3TokenMissing}">
            <div role="status" class="rounded-xl border border-sky-300 bg-sky-50 px-4 py-3 text-sm font-medium text-sky-900">
                <fmt:message key="history.e3_token_missing" />
            </div>
        </c:if>

        <c:choose>
            <c:when test="${empty entries}">
                <ui:emptyState title="${emptyTitle}" description="${emptyDesc}" />
            </c:when>
            <c:otherwise>
                <div class="overflow-x-auto rounded-2xl border border-line bg-card">
                    <table class="min-w-full divide-y divide-line text-left text-sm">
                        <thead class="bg-raised text-xs font-medium text-ink-secondary">
                        <tr>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="history.col.date" /></th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="history.col.type" /></th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="history.col.ref" /></th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="history.col.status" /></th>
                        </tr>
                        </thead>
                        <tbody class="divide-y divide-line bg-card">
                        <c:forEach var="entry" items="${entries}">
                            <tr>
                                <td class="px-4 py-3.5 font-mono text-xs text-ink-secondary"><c:out value="${entry.date()}" /></td>
                                <td class="px-4 py-3.5 font-medium text-ink"><c:out value="${entry.type()}" /></td>
                                <td class="px-4 py-3.5 text-ink-secondary">
                                    <c:out value="${entry.reference()}" />
                                    <c:if test="${entry.type() == 'BAIL'}">
                                        <a href="${ctx}/gestion/baux/${entry.entityId()}"
                                           class="ml-2 text-xs font-medium text-accent hover:underline">
                                            #<c:out value="${entry.entityId()}" />
                                        </a>
                                    </c:if>
                                </td>
                                <td class="px-4 py-3.5">
                                    <c:if test="${not empty entry.status()}">
                                        <ui:badge status="${entry.status()}" />
                                    </c:if>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</ui:layout>
