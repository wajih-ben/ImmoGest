<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="lease.detail.title" var="pageTitle" />
<fmt:message key="lease.revision.date" var="lblRevDate" />
<fmt:message key="lease.revision.new_rent" var="lblNewRent" />
<fmt:message key="lease.terminate.date" var="lblTermDate" />
<fmt:message key="lease.terminate.confirm" var="termConfirmMsg" />

<c:if test="${not empty fieldErrors['revisionDate']}"><fmt:message key="${fieldErrors['revisionDate']}" var="errRevDate" /></c:if>
<c:if test="${not empty fieldErrors['newRent']}"><fmt:message key="${fieldErrors['newRent']}" var="errNewRent" /></c:if>
<c:if test="${not empty fieldErrors['effectiveDate']}"><fmt:message key="${fieldErrors['effectiveDate']}" var="errTermDate" /></c:if>

<ui:layout title="${pageTitle} ${lease.reference()}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
                <div class="flex items-center gap-3">
                    <h1 class="text-2xl font-extrabold tracking-tight text-slate-900">
                        <c:out value="${lease.reference()}" />
                    </h1>
                    <ui:badge status="${lease.statut()}" />
                </div>
                <p class="mt-1 text-sm text-slate-600">
                    ID #<c:out value="${lease.id()}" /> &bull; <fmt:message key="property.detail.version" />: <c:out value="${lease.version()}" />
                </p>
            </div>
            <div class="flex flex-wrap gap-2">
                <a href="${ctx}/gestion/baux/${lease.id()}/etats-des-lieux"
                   class="inline-flex items-center rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-800">
                    <fmt:message key="lease.detail.inspections_link" />
                </a>
                <a href="${ctx}/gestion/biens/${lease.bienId()}"
                   class="inline-flex items-center rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100">
                    <fmt:message key="property.detail.title" /> #<c:out value="${lease.bienId()}" />
                </a>
            </div>
        </div>

        <c:if test="${hasConflictError}">
            <div role="alert" class="rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm font-medium text-amber-900">
                <fmt:message key="inspection.conflict_banner" />
            </div>
        </c:if>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="form.error.banner" />
                <c:if test="${not empty formErrorDetail}">
                    <p class="mt-1 font-normal"><c:out value="${formErrorDetail}" /></p>
                </c:if>
            </div>
        </c:if>

        <c:if test="${lastRevision != null}">
            <div class="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-950">
                <fmt:message key="lease.revision.summary">
                    <fmt:param value="${lastRevision.previousRent()}" />
                    <fmt:param value="${lastRevision.newRent()}" />
                    <fmt:param value="${lastRevision.indexPercent()}" />
                </fmt:message>
            </div>
        </c:if>

        <dl class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-xs text-sm">
            <div>
                <dt class="text-xs font-medium text-slate-500"><fmt:message key="lease.detail.dates" /></dt>
                <dd class="mt-1 font-semibold text-slate-900"><c:out value="${lease.dateDebut()}" /> &rarr; <c:out value="${lease.dateFin()}" /></dd>
            </div>
            <div>
                <dt class="text-xs font-medium text-slate-500"><fmt:message key="lease.detail.rent" /></dt>
                <dd class="mt-1 font-semibold text-slate-900"><c:out value="${lease.loyerMensuel()}" /> MAD</dd>
            </div>
            <div>
                <dt class="text-xs font-medium text-slate-500"><fmt:message key="lease.detail.charges" /></dt>
                <dd class="mt-1 font-semibold text-slate-900"><c:out value="${lease.chargesMensuelles()}" /> MAD</dd>
            </div>
            <div>
                <dt class="text-xs font-medium text-slate-500"><fmt:message key="lease.detail.deposit" /></dt>
                <dd class="mt-1 font-semibold text-slate-900"><c:out value="${lease.depotGarantie()}" /> MAD</dd>
            </div>
        </dl>

        <div class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-4">
            <h2 class="text-base font-bold text-slate-900"><fmt:message key="lease.pdf.heading" /></h2>
            <p role="note" class="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-xs font-medium text-amber-900">
                <fmt:message key="lease.pdf.notice" />
            </p>
            <div class="flex flex-wrap items-center gap-3">
                <c:if test="${lease.statut() == 'ACTIF'}">
                    <form method="post" action="${ctx}/gestion/baux/${lease.id()}/pdf">
                        <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                        <button type="submit"
                                class="inline-flex items-center rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-800">
                            <fmt:message key="lease.pdf.generate" />
                        </button>
                    </form>
                </c:if>
                <a href="${ctx}/gestion/documents/baux/${lease.id()}/pdf"
                   class="inline-flex items-center rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100">
                    <fmt:message key="lease.pdf.download" />
                </a>
            </div>
        </div>

        <c:if test="${lease.statut() == 'EN_ATTENTE_SIGNATURE'}">
            <div role="status" class="rounded-2xl border border-amber-200 bg-amber-50 p-6 text-sm text-amber-950">
                <h2 class="font-bold"><fmt:message key="lease.pending.heading" /></h2>
                <p class="mt-1"><fmt:message key="lease.pending.notice" /></p>
            </div>
        </c:if>

        <c:if test="${lease.statut() == 'ACTIF'}">
            <div class="grid grid-cols-1 gap-6 lg:grid-cols-2">
                <form method="post" action="${ctx}/gestion/baux/${lease.id()}/revision"
                      class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-4">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="expectedVersion" value="${fn:escapeXml(lease.version())}" />
                    <h2 class="text-base font-bold text-slate-900"><fmt:message key="lease.revision.heading" /></h2>
                    <p class="text-xs text-slate-600">
                        <fmt:message key="lease.revision.help">
                            <fmt:param value="${lease.indiceRevisionPercent()}" />
                        </fmt:message>
                    </p>
                    <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                        <ui:field id="rev-date" name="revisionDate" label="${lblRevDate}" type="date"
                                  value="${formValues['revisionDate']}" required="true" error="${errRevDate}" />
                        <ui:field id="rev-rent" name="newRent" label="${lblNewRent}"
                                  value="${formValues['newRent']}" required="true" placeholder="4100.00" error="${errNewRent}" />
                    </div>
                    <button type="submit"
                            class="inline-flex items-center rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-800">
                        <fmt:message key="lease.revision.submit" />
                    </button>
                </form>

                <form method="post" action="${ctx}/gestion/baux/${lease.id()}/resiliation"
                      data-confirm="${fn:escapeXml(termConfirmMsg)}"
                      class="rounded-2xl border border-rose-200 bg-rose-50/40 p-6 space-y-4">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="expectedVersion" value="${fn:escapeXml(lease.version())}" />
                    <h2 class="text-base font-bold text-rose-900"><fmt:message key="lease.terminate.heading" /></h2>
                    <p class="text-xs text-rose-800"><fmt:message key="lease.terminate.help" /></p>
                    <ui:field id="term-date" name="effectiveDate" label="${lblTermDate}" type="date"
                              value="${formValues['effectiveDate']}" required="true" error="${errTermDate}" />
                    <button type="submit"
                            class="inline-flex items-center rounded-lg bg-rose-700 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-800">
                        <fmt:message key="lease.terminate.submit" />
                    </button>
                </form>
            </div>
        </c:if>
    </section>
</ui:layout>
