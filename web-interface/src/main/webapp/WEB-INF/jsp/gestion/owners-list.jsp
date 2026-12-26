<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="owner.list.title" var="pageTitle" />
<fmt:message key="owner.list.empty.title" var="emptyTitle" />
<fmt:message key="owner.list.empty.desc" var="emptyDesc" />

<ui:layout title="${pageTitle}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
            <div>
                <h1 class="text-2xl font-medium tracking-tight text-ink">
                    <fmt:message key="owner.list.title" />
                </h1>
                <p class="mt-1 text-sm text-ink-secondary"><fmt:message key="owner.list.subtitle" /></p>
            </div>
            <a href="${ctx}/gestion/proprietaires/nouveau"
               class="ig-btn-primary self-start">
                <fmt:message key="nav.owners_new" />
            </a>
        </div>

        <c:choose>
            <c:when test="${empty ownerPage.items()}">
                <ui:emptyState title="${emptyTitle}" description="${emptyDesc}">
                    <a href="${ctx}/gestion/proprietaires/nouveau"
                       class="ig-btn-primary">
                        <fmt:message key="nav.owners_new" />
                    </a>
                </ui:emptyState>
            </c:when>
            <c:otherwise>
                <div class="overflow-x-auto rounded-2xl border border-line bg-card">
                    <table class="min-w-full divide-y divide-line text-left text-sm">
                        <thead class="bg-raised text-xs font-medium text-ink-secondary">
                        <tr>
                            <th scope="col" class="px-4 py-3.5">ID</th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="owner.list.col.name" /></th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="owner.list.col.email" /></th>
                            <th scope="col" class="px-4 py-3.5 text-right"><fmt:message key="owner.list.col.actions" /></th>
                        </tr>
                        </thead>
                        <tbody class="divide-y divide-line bg-card">
                        <c:forEach var="owner" items="${ownerPage.items()}">
                            <tr class="hover:bg-raised">
                                <td class="px-4 py-3.5 font-mono text-xs text-ink-secondary">#<c:out value="${owner.id()}" /></td>
                                <td class="px-4 py-3.5 font-medium text-ink">
                                    <c:out value="${owner.prenom()}" /> <c:out value="${owner.nom()}" />
                                </td>
                                <td class="px-4 py-3.5 text-ink-secondary"><c:out value="${owner.email()}" /></td>
                                <td class="px-4 py-3.5 text-right space-x-2 whitespace-nowrap">
                                    <a href="${ctx}/gestion/proprietaires/${owner.id()}/mandats"
                                       class="ig-btn-secondary-sm">
                                        <fmt:message key="owner.list.action.mandates" />
                                    </a>
                                    <a href="${ctx}/gestion/biens/nouveau?proprietaireId=${owner.id()}"
                                       class="ig-btn-primary-sm">
                                        <fmt:message key="owner.list.action.add_property" />
                                    </a>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>

                <ui:pagination baseUrl="${ctx}/gestion/proprietaires"
                               page="${ownerPage.page()}"
                               pageSize="${ownerPage.pageSize()}"
                               total="${ownerPage.total()}" />
            </c:otherwise>
        </c:choose>
    </section>
</ui:layout>
