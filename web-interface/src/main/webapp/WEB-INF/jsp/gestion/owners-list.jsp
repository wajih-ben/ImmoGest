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
                <h1 class="text-2xl font-extrabold tracking-tight text-slate-900">
                    <fmt:message key="owner.list.title" />
                </h1>
                <p class="mt-1 text-sm text-slate-600"><fmt:message key="owner.list.subtitle" /></p>
            </div>
            <a href="${ctx}/gestion/proprietaires/nouveau"
               class="inline-flex items-center self-start rounded-lg bg-indigo-700 px-4 py-2.5 text-sm font-semibold text-white shadow-xs hover:bg-indigo-800">
                <fmt:message key="nav.owners_new" />
            </a>
        </div>

        <c:choose>
            <c:when test="${empty ownerPage.items()}">
                <ui:emptyState title="${emptyTitle}" description="${emptyDesc}">
                    <a href="${ctx}/gestion/proprietaires/nouveau"
                       class="inline-flex items-center rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-800">
                        <fmt:message key="nav.owners_new" />
                    </a>
                </ui:emptyState>
            </c:when>
            <c:otherwise>
                <div class="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-xs">
                    <table class="min-w-full divide-y divide-slate-200 text-left text-sm">
                        <thead class="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-600">
                        <tr>
                            <th scope="col" class="px-4 py-3.5">ID</th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="owner.list.col.name" /></th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="owner.list.col.email" /></th>
                            <th scope="col" class="px-4 py-3.5 text-right"><fmt:message key="owner.list.col.actions" /></th>
                        </tr>
                        </thead>
                        <tbody class="divide-y divide-slate-100 bg-white">
                        <c:forEach var="owner" items="${ownerPage.items()}">
                            <tr class="hover:bg-slate-50/70">
                                <td class="px-4 py-3.5 font-mono text-xs text-slate-600">#<c:out value="${owner.id()}" /></td>
                                <td class="px-4 py-3.5 font-semibold text-slate-900">
                                    <c:out value="${owner.prenom()}" /> <c:out value="${owner.nom()}" />
                                </td>
                                <td class="px-4 py-3.5 text-slate-700"><c:out value="${owner.email()}" /></td>
                                <td class="px-4 py-3.5 text-right space-x-2 whitespace-nowrap">
                                    <a href="${ctx}/gestion/proprietaires/${owner.id()}/mandats"
                                       class="inline-flex items-center rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                                        <fmt:message key="owner.list.action.mandates" />
                                    </a>
                                    <a href="${ctx}/gestion/biens/nouveau?proprietaireId=${owner.id()}"
                                       class="inline-flex items-center rounded-lg bg-indigo-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-800">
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
