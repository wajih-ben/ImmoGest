<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="acc.page.title" var="pageTitle" />

<ui:layout title="${pageTitle}" page="comptable">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
            <div>
                <h1 class="text-2xl font-medium tracking-tight text-ink">
                    <fmt:message key="acc.page.title" />
                </h1>
                <p class="mt-1 text-sm text-ink-secondary">
                    <fmt:message key="acc.page.subtitle" />
                </p>
            </div>
            <a href="${ctx}/dashboard" class="ig-btn-secondary">
                <fmt:message key="nav.dashboard" />
            </a>
        </div>

        <div class="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <article class="ig-card p-6 space-y-4">
                <h2 class="text-base font-medium text-ink"><fmt:message key="acc.calls.heading" /></h2>
                <c:choose>
                    <c:when test="${!rentCalls.available()}">
                        <p class="rounded-lg border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-900">
                            <fmt:message key="portal.e3.unavailable" />
                        </p>
                    </c:when>
                    <c:when test="${empty rentCalls.items()}">
                        <p class="text-sm text-ink-secondary"><fmt:message key="acc.calls.empty" /></p>
                    </c:when>
                    <c:otherwise>
                        <div class="overflow-x-auto">
                            <table class="min-w-full divide-y divide-line text-sm">
                                <thead class="bg-raised text-left text-xs font-medium text-ink-secondary">
                                <tr>
                                    <th class="px-3 py-2">#</th>
                                    <th class="px-3 py-2"><fmt:message key="acc.col.lease_id" /></th>
                                    <th class="px-3 py-2"><fmt:message key="portal.col.period" /></th>
                                    <th class="px-3 py-2"><fmt:message key="acc.col.amount" /></th>
                                    <th class="px-3 py-2"><fmt:message key="portal.col.status" /></th>
                                </tr>
                                </thead>
                                <tbody class="divide-y divide-line">
                                <c:forEach var="rc" items="${rentCalls.items()}">
                                    <tr>
                                        <td class="px-3 py-2 ig-ref"><c:out value="${rc.id()}" /></td>
                                        <td class="px-3 py-2"><c:out value="${rc.bailId()}" /></td>
                                        <td class="px-3 py-2"><c:out value="${rc.periode()}" /></td>
                                        <td class="px-3 py-2"><c:out value="${rc.montantTotal()}" /> MAD</td>
                                        <td class="px-3 py-2"><ui:badge value="${rc.statut()}" /></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </article>

            <article class="ig-card p-6 space-y-4">
                <h2 class="text-base font-medium text-ink"><fmt:message key="acc.overdue.heading" /></h2>
                <c:choose>
                    <c:when test="${!overdueCases.available()}">
                        <p class="rounded-lg border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-900">
                            <fmt:message key="portal.e3.unavailable" />
                        </p>
                    </c:when>
                    <c:when test="${empty overdueCases.items()}">
                        <p class="text-sm text-ink-secondary"><fmt:message key="acc.overdue.empty" /></p>
                    </c:when>
                    <c:otherwise>
                        <div class="overflow-x-auto">
                            <table class="min-w-full divide-y divide-line text-sm">
                                <thead class="bg-raised text-left text-xs font-medium text-ink-secondary">
                                <tr>
                                    <th class="px-3 py-2">#</th>
                                    <th class="px-3 py-2"><fmt:message key="acc.col.call_id" /></th>
                                    <th class="px-3 py-2"><fmt:message key="acc.col.amount_due" /></th>
                                    <th class="px-3 py-2"><fmt:message key="portal.col.status" /></th>
                                </tr>
                                </thead>
                                <tbody class="divide-y divide-line">
                                <c:forEach var="ov" items="${overdueCases.items()}">
                                    <tr>
                                        <td class="px-3 py-2 ig-ref"><c:out value="${ov.id()}" /></td>
                                        <td class="px-3 py-2"><c:out value="${ov.appelLoyerId()}" /></td>
                                        <td class="px-3 py-2"><c:out value="${ov.montantDu()}" /> MAD</td>
                                        <td class="px-3 py-2"><ui:badge value="${ov.statutGarantie()}" /></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </article>
        </div>

        <article class="ig-card p-6 space-y-4">
            <h2 class="text-base font-medium text-ink"><fmt:message key="acc.leases.heading" /></h2>
            <c:choose>
                <c:when test="${empty leases}">
                    <p class="text-sm text-ink-secondary"><fmt:message key="acc.leases.empty" /></p>
                </c:when>
                <c:otherwise>
                    <div class="overflow-x-auto">
                        <table class="min-w-full divide-y divide-line text-sm">
                            <thead class="bg-raised text-left text-xs font-medium text-ink-secondary">
                            <tr>
                                <th class="px-3 py-2"><fmt:message key="property.lease.reference" /></th>
                                <th class="px-3 py-2"><fmt:message key="property.field.reference" /></th>
                                <th class="px-3 py-2"><fmt:message key="property.field.ville" /></th>
                                <th class="px-3 py-2"><fmt:message key="property.field.owner" /></th>
                                <th class="px-3 py-2"><fmt:message key="property.field.loyer_base" /></th>
                                <th class="px-3 py-2"><fmt:message key="property.field.charges" /></th>
                                <th class="px-3 py-2"><fmt:message key="portal.col.status" /></th>
                            </tr>
                            </thead>
                            <tbody class="divide-y divide-line">
                            <c:forEach var="l" items="${leases}">
                                <tr>
                                    <td class="px-3 py-2 ig-ref"><c:out value="${l.bailReference()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${l.bienReference()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${l.ville()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${l.proprietaireNom()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${l.loyerMensuel()}" /> MAD</td>
                                    <td class="px-3 py-2"><c:out value="${l.chargesMensuelles()}" /> MAD</td>
                                    <td class="px-3 py-2"><ui:badge value="${l.statut()}" /></td>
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
