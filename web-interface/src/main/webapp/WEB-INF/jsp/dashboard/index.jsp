<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="dash.page.title" var="pageTitle" />
<fmt:message key="biens.filter.ville" var="lblVille" />
<fmt:message key="dash.filter.manager_id" var="lblMgrId" />
<fmt:message key="dash.filter.owner_id" var="lblOwnerId" />
<fmt:message key="owner.field.date_debut" var="lblDebut" />
<fmt:message key="owner.field.date_fin" var="lblFin" />

<c:if test="${not empty fieldErrors['gestionnaireId']}"><fmt:message key="${fieldErrors['gestionnaireId']}" var="errMgrId" /></c:if>
<c:if test="${not empty fieldErrors['proprietaireId']}"><fmt:message key="${fieldErrors['proprietaireId']}" var="errOwnerId" /></c:if>
<c:if test="${not empty fieldErrors['dateDebut']}"><fmt:message key="${fieldErrors['dateDebut']}" var="errDebut" /></c:if>
<c:if test="${not empty fieldErrors['dateFin']}"><fmt:message key="${fieldErrors['dateFin']}" var="errFin" /></c:if>

<ui:layout title="${pageTitle}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
            <div>
                <h1 class="text-2xl font-medium tracking-tight text-ink">
                    <fmt:message key="dash.page.title" />
                </h1>
                <p class="mt-1 text-sm text-ink-secondary"><fmt:message key="dash.page.subtitle" /></p>
            </div>
            <div class="flex flex-wrap gap-2">
                <a href="${ctx}/dashboard/export?format=xlsx&amp;ville=${fn:escapeXml(formValues['ville'])}&amp;gestionnaireId=${fn:escapeXml(formValues['gestionnaireId'])}&amp;proprietaireId=${fn:escapeXml(formValues['proprietaireId'])}&amp;dateDebut=${fn:escapeXml(formValues['dateDebut'])}&amp;dateFin=${fn:escapeXml(formValues['dateFin'])}"
                   class="inline-flex items-center rounded-lg border border-emerald-300 bg-emerald-50 px-4 py-2 text-xs font-medium text-emerald-800 hover:bg-emerald-100">
                    <fmt:message key="dash.export.excel" />
                </a>
                <a href="${ctx}/dashboard/export?format=pdf&amp;ville=${fn:escapeXml(formValues['ville'])}&amp;gestionnaireId=${fn:escapeXml(formValues['gestionnaireId'])}&amp;proprietaireId=${fn:escapeXml(formValues['proprietaireId'])}&amp;dateDebut=${fn:escapeXml(formValues['dateDebut'])}&amp;dateFin=${fn:escapeXml(formValues['dateFin'])}"
                   class="ig-btn-primary-sm">
                    <fmt:message key="dash.export.pdf" />
                </a>
            </div>
        </div>

        <form method="get" action="${ctx}/dashboard" class="ig-card p-5 space-y-4">
            <h2 class="text-base font-medium text-ink"><fmt:message key="dash.filter.heading" /></h2>
            <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-5">
                <ui:field id="dash-ville" name="ville" label="${lblVille}" value="${formValues['ville']}" />
                <c:if test="${currentUser.role() == 'ADMIN' || currentUser.role() == 'COMPTABLE'}">
                    <ui:field id="dash-mgr" name="gestionnaireId" label="${lblMgrId}" type="number" min="1"
                              value="${formValues['gestionnaireId']}" error="${errMgrId}" />
                </c:if>
                <c:if test="${currentUser.role() != 'PROPRIETAIRE'}">
                    <ui:field id="dash-owner" name="proprietaireId" label="${lblOwnerId}" type="number" min="1"
                              value="${formValues['proprietaireId']}" error="${errOwnerId}" />
                </c:if>
                <ui:field id="dash-debut" name="dateDebut" label="${lblDebut}" type="date"
                          value="${formValues['dateDebut']}" error="${errDebut}" />
                <ui:field id="dash-fin" name="dateFin" label="${lblFin}" type="date"
                          value="${formValues['dateFin']}" error="${errFin}" />
            </div>
            <div class="flex gap-3">
                <button type="submit" class="ig-btn-primary">
                    <fmt:message key="biens.filter.submit" />
                </button>
                <a href="${ctx}/dashboard" class="ig-btn-secondary">
                    <fmt:message key="biens.filter.reset" />
                </a>
            </div>
        </form>

        <c:if test="${report != null}">
            <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                <article class="ig-card p-5">
                    <p class="text-xs font-medium text-ink-muted"><fmt:message key="dash.kpi.occupancy" /></p>
                    <p class="mt-2 font-display text-3xl font-normal text-accent"><c:out value="${report.occupancyRatePercent()}" /> %</p>
                </article>
                <article class="ig-card p-5">
                    <p class="text-xs font-medium text-ink-muted"><fmt:message key="dash.kpi.active_leases" /></p>
                    <p class="mt-2 font-display text-3xl font-normal text-ink"><c:out value="${report.activeLeasesCount()}" /></p>
                </article>
                <article class="ig-card p-5">
                    <p class="text-xs font-medium text-ink-muted"><fmt:message key="dash.kpi.applications" /></p>
                    <p class="mt-2 font-display text-3xl font-normal text-amber-700"><c:out value="${report.pendingApplicationsCount()}" /></p>
                </article>
                <article class="ig-card p-5">
                    <p class="text-xs font-medium text-ink-muted"><fmt:message key="dash.kpi.fees" /></p>
                    <p class="mt-2 font-display text-3xl font-normal text-emerald-700"><c:out value="${report.estimatedMonthlyFeesMad()}" /> MAD</p>
                </article>
            </div>

            <c:if test="${e3Summary != null}">
                <section aria-labelledby="e3-metrics-heading" class="ig-card p-6 space-y-4">
                    <h2 id="e3-metrics-heading" class="text-base font-medium text-ink"><fmt:message key="dash.e3.title" /></h2>
                    <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
                        <article class="rounded-xl border border-line bg-raised p-4">
                            <p class="text-xs font-medium text-ink-muted"><fmt:message key="dash.e3.interventions" /></p>
                            <p class="mt-1 text-2xl font-medium text-ink">
                                <c:choose>
                                    <c:when test="${e3Summary.interventions().available()}"><c:out value="${e3Summary.interventions().totalCount()}" /></c:when>
                                    <c:otherwise><span class="text-sm font-medium text-ink-muted"><fmt:message key="dash.e3.unavailable" /></span></c:otherwise>
                                </c:choose>
                            </p>
                        </article>
                        <article class="rounded-xl border border-line bg-raised p-4">
                            <p class="text-xs font-medium text-ink-muted"><fmt:message key="dash.e3.incidents" /></p>
                            <p class="mt-1 text-2xl font-medium text-ink">
                                <c:choose>
                                    <c:when test="${e3Summary.incidents().available()}"><c:out value="${e3Summary.incidents().totalCount()}" /></c:when>
                                    <c:otherwise><span class="text-sm font-medium text-ink-muted"><fmt:message key="dash.e3.unavailable" /></span></c:otherwise>
                                </c:choose>
                            </p>
                        </article>
                        <article class="rounded-xl border border-line bg-raised p-4">
                            <p class="text-xs font-medium text-ink-muted"><fmt:message key="dash.e3.rents" /></p>
                            <p class="mt-1 text-2xl font-medium text-ink">
                                <c:choose>
                                    <c:when test="${e3Summary.rentSchedules().available()}"><c:out value="${e3Summary.rentSchedules().totalCount()}" /></c:when>
                                    <c:otherwise><span class="text-sm font-medium text-ink-muted"><fmt:message key="dash.e3.unavailable" /></span></c:otherwise>
                                </c:choose>
                            </p>
                        </article>
                    </div>
                </section>
            </c:if>

            <div class="grid grid-cols-1 gap-6 lg:grid-cols-2">
                <section class="ig-card p-6 space-y-4">
                    <h2 class="text-base font-medium text-ink"><fmt:message key="dash.chart.portfolio_status" /></h2>
                    <c:set var="totalProps" value="${report.availableCount() + report.reservedCount() + report.rentedCount() + report.archivedCount()}" />
                    <c:set var="safeTotal" value="${totalProps > 0 ? totalProps : 1}" />

                    <div class="space-y-3 text-sm">
                        <div>
                            <div class="flex justify-between font-medium text-ink-secondary">
                                <span>DISPONIBLE</span>
                                <span><c:out value="${report.availableCount()}" /></span>
                            </div>
                            <svg class="mt-1 h-3 w-full rounded-full bg-raised" role="img" aria-label="DISPONIBLE">
                                <rect x="0" y="0" height="12" width="${(report.availableCount() * 100) / safeTotal}%" rx="6" class="fill-emerald-600" />
                            </svg>
                        </div>
                        <div>
                            <div class="flex justify-between font-medium text-ink-secondary">
                                <span>RESERVE</span>
                                <span><c:out value="${report.reservedCount()}" /></span>
                            </div>
                            <svg class="mt-1 h-3 w-full rounded-full bg-raised" role="img" aria-label="RESERVE">
                                <rect x="0" y="0" height="12" width="${(report.reservedCount() * 100) / safeTotal}%" rx="6" class="fill-amber-500" />
                            </svg>
                        </div>
                        <div>
                            <div class="flex justify-between font-medium text-ink-secondary">
                                <span>LOUE</span>
                                <span><c:out value="${report.rentedCount()}" /></span>
                            </div>
                            <svg class="mt-1 h-3 w-full rounded-full bg-raised" role="img" aria-label="LOUE">
                                <rect x="0" y="0" height="12" width="${(report.rentedCount() * 100) / safeTotal}%" rx="6" class="fill-accent" />
                            </svg>
                        </div>
                        <div>
                            <div class="flex justify-between font-medium text-ink-secondary">
                                <span>ARCHIVE</span>
                                <span><c:out value="${report.archivedCount()}" /></span>
                            </div>
                            <svg class="mt-1 h-3 w-full rounded-full bg-raised" role="img" aria-label="ARCHIVE">
                                <rect x="0" y="0" height="12" width="${(report.archivedCount() * 100) / safeTotal}%" rx="6" class="fill-ink-muted" />
                            </svg>
                        </div>
                    </div>
                </section>

                <section class="ig-card p-6 space-y-4">
                    <h2 class="text-base font-medium text-ink"><fmt:message key="dash.chart.by_city" /></h2>
                    <c:choose>
                        <c:when test="${empty report.byCity()}">
                            <p class="text-sm text-ink-muted"><fmt:message key="ui.empty.default" /></p>
                        </c:when>
                        <c:otherwise>
                            <div class="overflow-x-auto">
                                <table class="min-w-full divide-y divide-line text-left text-sm">
                                    <thead class="text-xs font-medium text-ink-muted">
                                    <tr>
                                        <th scope="col" class="py-2"><fmt:message key="biens.filter.ville" /></th>
                                        <th scope="col" class="py-2">Total</th>
                                        <th scope="col" class="py-2">LOUE</th>
                                        <th scope="col" class="py-2">DISPONIBLE</th>
                                    </tr>
                                    </thead>
                                    <tbody class="divide-y divide-line">
                                    <c:forEach var="c" items="${report.byCity()}">
                                        <tr>
                                            <td class="py-2 font-medium text-ink"><c:out value="${c.ville()}" /></td>
                                            <td class="py-2 text-ink-secondary"><c:out value="${c.total()}" /></td>
                                            <td class="py-2 text-accent font-medium"><c:out value="${c.rented()}" /></td>
                                            <td class="py-2 text-emerald-700 font-medium"><c:out value="${c.available()}" /></td>
                                        </tr>
                                    </c:forEach>
                                    </tbody>
                                </table>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>
            </div>

            <div role="note" class="rounded-xl border border-line bg-card p-4 text-xs text-ink-secondary">
                <fmt:message key="dash.e3_note" />
            </div>
        </c:if>
    </section>
</ui:layout>
