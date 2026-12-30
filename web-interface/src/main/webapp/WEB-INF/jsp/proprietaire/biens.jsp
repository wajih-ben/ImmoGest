<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="owner.portal.title" var="pageTitle" />

<ui:layout title="${pageTitle}" page="proprietaire">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
            <div>
                <h1 class="text-2xl font-medium tracking-tight text-ink">
                    <fmt:message key="owner.portal.title" />
                </h1>
                <p class="mt-1 text-sm text-ink-secondary">
                    <fmt:message key="owner.portal.subtitle" />
                </p>
            </div>
            <a href="${ctx}/dashboard" class="ig-btn-secondary">
                <fmt:message key="nav.dashboard" />
            </a>
        </div>

        <c:if test="${not empty selectedProperty}">
            <article class="ig-card p-6 space-y-3">
                <h2 class="text-xl font-medium text-ink"><c:out value="${selectedProperty.reference()}" /> — <c:out value="${selectedProperty.ville()}" /></h2>
                <p class="text-ink-secondary"><c:out value="${selectedProperty.typeDiscriminant()}" /> · <c:out value="${selectedProperty.quartier()}" /></p>
                <dl class="grid grid-cols-2 gap-4 text-sm sm:grid-cols-4">
                    <div><dt><fmt:message key="property.field.surface" /></dt><dd><c:out value="${selectedProperty.surface()}" /> m²</dd></div>
                    <div><dt><fmt:message key="biens.col.rooms" /></dt><dd><c:out value="${selectedProperty.nbPieces()}" /></dd></div>
                    <div><dt><fmt:message key="property.field.loyer_base" /></dt><dd><c:out value="${selectedProperty.loyerBase()}" /> MAD</dd></div>
                    <div><dt><fmt:message key="portal.col.status" /></dt><dd><ui:badge status="${selectedProperty.statut()}" /></dd></div>
                </dl>
            </article>
        </c:if>

        <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <article class="ig-card p-5">
                <p class="text-xs font-medium text-ink-muted"><fmt:message key="owner.portal.kpi.total" /></p>
                <p class="mt-2 font-display text-3xl font-normal text-ink"><c:out value="${portfolio.properties().size()}" /></p>
            </article>
            <article class="ig-card p-5">
                <p class="text-xs font-medium text-ink-muted"><fmt:message key="owner.portal.kpi.rented" /></p>
                <p class="mt-2 font-display text-3xl font-normal text-accent"><c:out value="${portfolio.rentedCount()}" /></p>
            </article>
            <article class="ig-card p-5">
                <p class="text-xs font-medium text-ink-muted"><fmt:message key="owner.portal.kpi.available" /></p>
                <p class="mt-2 font-display text-3xl font-normal text-ink"><c:out value="${portfolio.availableCount()}" /></p>
            </article>
        </div>

        <article class="ig-card p-6 space-y-4">
            <h2 class="text-base font-medium text-ink"><fmt:message key="owner.portal.properties.heading" /></h2>
            <c:choose>
                <c:when test="${empty portfolio.properties()}">
                    <p class="text-sm text-ink-secondary"><fmt:message key="owner.portal.properties.empty" /></p>
                </c:when>
                <c:otherwise>
                    <div class="overflow-x-auto">
                        <table class="min-w-full divide-y divide-line text-sm">
                            <thead class="bg-raised text-left text-xs font-medium text-ink-secondary">
                            <tr>
                                <th class="px-3 py-2"><fmt:message key="property.field.reference" /></th>
                                <th class="px-3 py-2"><fmt:message key="property.field.subtype" /></th>
                                <th class="px-3 py-2"><fmt:message key="property.field.ville" /></th>
                                <th class="px-3 py-2"><fmt:message key="property.field.surface" /></th>
                                <th class="px-3 py-2"><fmt:message key="property.field.loyer_base" /></th>
                                <th class="px-3 py-2"><fmt:message key="portal.col.status" /></th>
                            </tr>
                            </thead>
                            <tbody class="divide-y divide-line">
                            <c:forEach var="prop" items="${portfolio.properties()}">
                                <tr class="hover:bg-gray-50">
                                    <td class="px-3 py-2 ig-ref"><a class="underline" href="${ctx}/proprietaire/biens?bienId=${prop.id()}"><c:out value="${prop.reference()}" /></a></td>
                                    <td class="px-3 py-2"><c:out value="${prop.typeDiscriminant()}" /></td>
                                    <td class="px-3 py-2"><c:out value="${prop.ville()}" /><c:if test="${not empty prop.quartier()}"> — <c:out value="${prop.quartier()}" /></c:if></td>
                                    <td class="px-3 py-2"><c:out value="${prop.surface()}" /> m&sup2;</td>
                                    <td class="px-3 py-2"><c:out value="${prop.loyerBase()}" /> MAD</td>
                                    <td class="px-3 py-2"><ui:badge status="${prop.statut()}" /></td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:otherwise>
            </c:choose>
        </article>

        <div class="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <article class="ig-card p-6 space-y-4">
                <h2 class="text-base font-medium text-ink"><fmt:message key="owner.portal.mandates.heading" /></h2>
                <c:choose>
                    <c:when test="${empty portfolio.mandates()}">
                        <p class="text-sm text-ink-secondary"><fmt:message key="owner.portal.mandates.empty" /></p>
                    </c:when>
                    <c:otherwise>
                        <div class="overflow-x-auto">
                            <table class="min-w-full divide-y divide-line text-sm">
                                <thead class="bg-raised text-left text-xs font-medium text-ink-secondary">
                                <tr>
                                    <th class="px-3 py-2"><fmt:message key="owner.field.mandat_ref" /></th>
                                    <th class="px-3 py-2"><fmt:message key="owner.field.taux" /></th>
                                    <th class="px-3 py-2"><fmt:message key="portal.col.period" /></th>
                                    <th class="px-3 py-2"><fmt:message key="portal.col.status" /></th>
                                </tr>
                                </thead>
                                <tbody class="divide-y divide-line">
                                <c:forEach var="m" items="${portfolio.mandates()}">
                                    <tr>
                                        <td class="px-3 py-2 ig-ref"><c:out value="${m.reference()}" /></td>
                                        <td class="px-3 py-2"><c:out value="${m.tauxHonoraires()}" /> %</td>
                                        <td class="px-3 py-2"><c:out value="${m.dateDebut()}" /> &rarr; <c:out value="${m.dateFin()}" /></td>
                                        <td class="px-3 py-2"><ui:badge status="${m.statut()}" /></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </article>

            <article class="ig-card p-6 space-y-4">
                <h2 class="text-base font-medium text-ink"><fmt:message key="owner.portal.leases.heading" /></h2>
                <c:choose>
                    <c:when test="${empty portfolio.leases()}">
                        <p class="text-sm text-ink-secondary"><fmt:message key="owner.portal.leases.empty" /></p>
                    </c:when>
                    <c:otherwise>
                        <div class="overflow-x-auto">
                            <table class="min-w-full divide-y divide-line text-sm">
                                <thead class="bg-raised text-left text-xs font-medium text-ink-secondary">
                                <tr>
                                    <th class="px-3 py-2"><fmt:message key="property.lease.reference" /></th>
                                    <th class="px-3 py-2"><fmt:message key="property.field.reference" /></th>
                                    <th class="px-3 py-2"><fmt:message key="property.field.loyer_base" /></th>
                                    <th class="px-3 py-2"><fmt:message key="portal.col.status" /></th>
                                </tr>
                                </thead>
                                <tbody class="divide-y divide-line">
                                <c:forEach var="l" items="${portfolio.leases()}">
                                    <tr>
                                        <td class="px-3 py-2 ig-ref"><c:out value="${l.reference()}" /></td>
                                        <td class="px-3 py-2"><c:out value="${l.bienReference()}" /></td>
                                        <td class="px-3 py-2"><c:out value="${l.loyerMensuel()}" /> MAD</td>
                                        <td class="px-3 py-2"><ui:badge status="${l.statut()}" /></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </article>
        </div>
    </section>
</ui:layout>
