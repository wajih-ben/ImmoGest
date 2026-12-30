<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="tenant.home.title" var="pageTitle" />

<ui:layout title="${pageTitle}" page="tenant-home">
    <section class="mx-auto max-w-3xl space-y-6">
        <div>
            <h1 class="text-2xl font-medium tracking-tight text-ink">
                <fmt:message key="tenant.home.title" />
            </h1>
            <p class="mt-1 text-sm text-ink-secondary">
                <fmt:message key="tenant.home.subtitle" />
            </p>
        </div>

        <c:choose>
            <c:when test="${tenantHome == null || !tenantHome.hasHome()}">
                <article class="ig-card p-6 space-y-4">
                    <h2 class="text-base font-medium text-ink">
                        <fmt:message key="tenant.home.empty.title" />
                    </h2>
                    <p class="text-sm text-ink-secondary">
                        <fmt:message key="tenant.home.empty.description" />
                    </p>
                    <div class="flex flex-wrap gap-3">
                        <a href="${ctx}/biens" class="ig-btn-primary">
                            <fmt:message key="tenant.home.cta.browse" />
                        </a>
                        <a href="${ctx}/locataire/candidature" class="ig-btn-secondary">
                            <fmt:message key="nav.tenant_application" />
                        </a>
                    </div>
                </article>
            </c:when>
            <c:otherwise>
                <c:set var="home" value="${tenantHome.home()}" />
                <article class="ig-card p-6 space-y-5">
                    <div class="flex flex-wrap items-start justify-between gap-3">
                        <div>
                            <p class="ig-ref"><c:out value="${home.reference()}" /></p>
                            <h2 class="text-xl font-medium text-ink">
                                <c:out value="${home.ville()}" /><c:if test="${not empty home.quartier()}"> — <c:out value="${home.quartier()}" /></c:if>
                            </h2>
                            <p class="mt-1 text-sm text-ink-secondary">
                                <c:out value="${home.typeDiscriminant()}" />
                                <c:if test="${not empty home.rue()}"> · <c:out value="${home.rue()}" /></c:if>
                                <c:if test="${not empty home.codePostal()}"> · <c:out value="${home.codePostal()}" /></c:if>
                            </p>
                        </div>
                        <ui:badge status="${home.statutBien()}" />
                    </div>

                    <dl class="grid grid-cols-2 gap-4 text-sm sm:grid-cols-4">
                        <div>
                            <dt class="text-xs font-medium text-ink-muted"><fmt:message key="biens.col.surface" /></dt>
                            <dd class="font-medium text-ink"><c:out value="${home.surface()}" /> m²</dd>
                        </div>
                        <div>
                            <dt class="text-xs font-medium text-ink-muted"><fmt:message key="biens.col.rooms" /></dt>
                            <dd class="font-medium text-ink"><c:out value="${home.nbPieces()}" /></dd>
                        </div>
                        <div>
                            <dt class="text-xs font-medium text-ink-muted"><fmt:message key="biens.col.rent" /></dt>
                            <dd class="font-medium text-accent"><c:out value="${home.loyerBase()}" /> MAD</dd>
                        </div>
                        <div>
                            <dt class="text-xs font-medium text-ink-muted"><fmt:message key="biens.col.charges" /></dt>
                            <dd class="font-medium text-ink"><c:out value="${home.charges()}" /> MAD</dd>
                        </div>
                    </dl>
                </article>

                <c:if test="${home.statutCandidature() == 'RETENUE' || home.reserved()}">
                    <article class="ig-card p-6 space-y-3">
                        <div class="flex flex-wrap items-center justify-between gap-3">
                            <h2 class="text-base font-medium text-ink">
                                <fmt:message key="tenant.home.offer.heading" />
                            </h2>
                            <c:if test="${not empty home.statutCandidature()}">
                                <ui:badge status="${home.statutCandidature()}" />
                            </c:if>
                        </div>
                        <c:if test="${home.dateLimiteSignature() != null}">
                            <p class="text-sm text-ink">
                                <span class="text-ink-muted"><fmt:message key="tenant.home.offer.deadline" /></span>
                                <span class="ml-1 font-medium"><c:out value="${home.dateLimiteSignatureLabel()}" /></span>
                            </p>
                        </c:if>
                        <p class="text-sm text-ink-secondary">
                            <fmt:message key="tenant.home.offer.notice" />
                        </p>
                    </article>
                </c:if>

                <article class="ig-card p-6 space-y-3">
                    <div class="flex flex-wrap items-center justify-between gap-3">
                        <h2 class="text-base font-medium text-ink">
                            <fmt:message key="tenant.home.lease.heading" />
                        </h2>
                        <c:if test="${home.hasLease()}">
                            <ui:badge status="${home.statutBail()}" />
                        </c:if>
                    </div>
                    <c:choose>
                        <c:when test="${home.hasLease()}">
                            <dl class="grid grid-cols-1 gap-3 sm:grid-cols-2 text-sm">
                                <div>
                                    <dt class="text-xs font-medium text-ink-muted"><fmt:message key="property.lease.reference" /></dt>
                                    <dd class="font-medium text-ink ig-ref"><c:out value="${home.bailReference()}" /></dd>
                                </div>
                                <div>
                                    <dt class="text-xs font-medium text-ink-muted"><fmt:message key="property.lease.date_debut" /></dt>
                                    <dd class="font-medium text-ink"><c:out value="${home.dateDebut()}" /> → <c:out value="${home.dateFin()}" /></dd>
                                </div>
                                <div>
                                    <dt class="text-xs font-medium text-ink-muted"><fmt:message key="property.field.loyer_base" /></dt>
                                    <dd class="font-medium text-ink"><c:out value="${home.loyerMensuel()}" /> MAD</dd>
                                </div>
                                <div>
                                    <dt class="text-xs font-medium text-ink-muted"><fmt:message key="property.lease.deposit" /></dt>
                                    <dd class="font-medium text-ink"><c:out value="${home.depotGarantie()}" /> MAD</dd>
                                </div>
                            </dl>
                        </c:when>
                        <c:otherwise>
                            <p class="text-sm text-ink-secondary">
                                <fmt:message key="tenant.home.lease.pending" />
                            </p>
                        </c:otherwise>
                    </c:choose>
                </article>
            </c:otherwise>
        </c:choose>
    </section>
</ui:layout>
