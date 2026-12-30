<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="property.detail.title" var="pageTitle" />
<fmt:message key="property.field.rue" var="lblRue" />
<fmt:message key="property.field.ville" var="lblVille" />
<fmt:message key="property.field.quartier" var="lblQuartier" />
<fmt:message key="property.field.code_postal" var="lblCodePostal" />
<fmt:message key="property.field.surface" var="lblSurface" />
<fmt:message key="property.field.nb_pieces" var="lblNbPieces" />
<fmt:message key="property.field.loyer_base" var="lblLoyer" />
<fmt:message key="property.field.charges" var="lblCharges" />
<fmt:message key="property.detail.archive_confirm" var="archiveConfirmMsg" />
<fmt:message key="property.assign.candidature_id" var="lblAssignCand" />
<fmt:message key="property.lease.reference" var="lblLeaseRef" />
<fmt:message key="property.lease.date_debut" var="lblLeaseStart" />
<fmt:message key="property.lease.date_fin" var="lblLeaseEnd" />
<fmt:message key="property.lease.deposit" var="lblLeaseDeposit" />
<fmt:message key="property.lease.revision_percent" var="lblLeaseRev" />

<c:if test="${not empty fieldErrors['rue']}"><fmt:message key="${fieldErrors['rue']}" var="errRue" /></c:if>
<c:if test="${not empty fieldErrors['ville']}"><fmt:message key="${fieldErrors['ville']}" var="errVille" /></c:if>
<c:if test="${not empty fieldErrors['quartier']}"><fmt:message key="${fieldErrors['quartier']}" var="errQuartier" /></c:if>
<c:if test="${not empty fieldErrors['codePostal']}"><fmt:message key="${fieldErrors['codePostal']}" var="errCodePostal" /></c:if>
<c:if test="${not empty fieldErrors['surface']}"><fmt:message key="${fieldErrors['surface']}" var="errSurface" /></c:if>
<c:if test="${not empty fieldErrors['nbPieces']}"><fmt:message key="${fieldErrors['nbPieces']}" var="errNbPieces" /></c:if>
<c:if test="${not empty fieldErrors['loyerBase']}"><fmt:message key="${fieldErrors['loyerBase']}" var="errLoyer" /></c:if>
<c:if test="${not empty fieldErrors['charges']}"><fmt:message key="${fieldErrors['charges']}" var="errCharges" /></c:if>

<ui:layout title="${pageTitle} ${bien.reference()}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
                <div class="flex items-center gap-3">
                    <h1 class="text-2xl font-medium tracking-tight text-ink">
                        <c:out value="${bien.reference()}" />
                    </h1>
                    <ui:badge status="${bien.statut()}" />
                </div>
                <p class="mt-1 text-sm text-ink-secondary">
                    <c:out value="${bien.type()}" /> &bull; <c:out value="${bien.ville()}" />
                </p>
            </div>
            <div class="flex flex-wrap gap-2">
                <a href="${ctx}/gestion/documents?bienId=${bien.id()}"
                   class="ig-btn-secondary">
                    <fmt:message key="doc.nav.link" />
                </a>
                <a href="${ctx}/gestion/historique?bienId=${bien.id()}"
                   class="ig-btn-secondary">
                    <fmt:message key="history.nav.link" />
                </a>
                <a href="${ctx}/gestion/proprietaires/${bien.proprietaireId()}/mandats"
                   class="ig-btn-secondary">
                    <fmt:message key="owner.list.action.mandates" />
                </a>
            </div>
        </div>

        <c:if test="${hasConflictError}">
            <div role="alert" class="rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm font-medium text-amber-900">
                <fmt:message key="property.detail.conflict_banner" />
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

        <c:if test="${assignmentDto != null}">
            <div class="rounded-2xl border border-emerald-200 bg-emerald-50 p-5 text-sm text-emerald-950 space-y-1">
                <p class="font-medium">
                    <fmt:message key="property.assign.success">
                        <fmt:param value="${assignmentDto.dateLimiteSignature()}" />
                        <fmt:param value="${assignmentDto.waitingCount()}" />
                    </fmt:message>
                </p>
            </div>
        </c:if>

        <c:choose>
            <c:when test="${bien.statut() == 'DISPONIBLE'}">
                <form method="post" action="${ctx}/gestion/biens/${bien.id()}"
                      class="ig-card p-6 space-y-5">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="expectedVersion" value="${fn:escapeXml(formValues['expectedVersion'])}" />

                    <h2 class="text-base font-medium text-ink"><fmt:message key="property.detail.edit_heading" /></h2>
                    <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                        <ui:field id="edit-rue" name="rue" label="${lblRue}" value="${formValues['rue']}" required="true" error="${errRue}" />
                        <ui:field id="edit-ville" name="ville" label="${lblVille}" value="${formValues['ville']}" required="true" error="${errVille}" />
                        <ui:field id="edit-quartier" name="quartier" label="${lblQuartier}" value="${formValues['quartier']}" error="${errQuartier}" />
                        <ui:field id="edit-cp" name="codePostal" label="${lblCodePostal}" value="${formValues['codePostal']}" error="${errCodePostal}" />
                        <ui:field id="edit-surface" name="surface" label="${lblSurface}" value="${formValues['surface']}" required="true" error="${errSurface}" />
                        <ui:field id="edit-pieces" name="nbPieces" label="${lblNbPieces}" type="number" min="1" value="${formValues['nbPieces']}" required="true" error="${errNbPieces}" />
                        <ui:field id="edit-loyer" name="loyerBase" label="${lblLoyer}" value="${formValues['loyerBase']}" required="true" error="${errLoyer}" />
                        <ui:field id="edit-charges" name="charges" label="${lblCharges}" value="${formValues['charges']}" required="true" error="${errCharges}" />
                    </div>
                    <ui:propertyAiAssist endpoint="${ctx}/gestion/biens/ai-assist" rentInputId="edit-loyer" propertyType="${bien.type()}" />
                    <button type="submit"
                            class="ig-btn-primary">
                        <fmt:message key="property.detail.edit_submit" />
                    </button>
                </form>

                <form method="post" action="${ctx}/gestion/biens/${bien.id()}/attribution"
                      class="ig-card p-6 space-y-4">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="expectedVersion" value="${fn:escapeXml(bien.version())}" />
                    <h2 class="text-base font-medium text-ink"><fmt:message key="property.assign.heading" /></h2>
                    <p class="text-xs text-ink-secondary"><fmt:message key="property.assign.help" /></p>
                    <div class="max-w-sm space-y-1.5">
                        <label for="assign-cand-id" class="block text-sm font-medium text-ink"><c:out value="${lblAssignCand}" /></label>
                        <select id="assign-cand-id" name="candidatureId" required="required" class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm">
                            <option value=""><fmt:message key="property.application.choose" /></option>
                            <c:forEach var="choice" items="${applicationChoices}"><option value="${choice.id()}"><c:out value="${choice.label()}" /></option></c:forEach>
                        </select>
                    </div>
                    <button type="submit"
                            class="ig-btn-primary">
                        <fmt:message key="property.assign.submit" />
                    </button>
                </form>

                <form method="post" action="${ctx}/gestion/biens/${bien.id()}/archivage"
                      data-confirm="${fn:escapeXml(archiveConfirmMsg)}"
                      class="rounded-2xl border border-rose-200 bg-rose-50/40 p-6 space-y-3">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="expectedVersion" value="${fn:escapeXml(bien.version())}" />
                    <h2 class="text-base font-medium text-rose-900"><fmt:message key="property.detail.archive_heading" /></h2>
                    <p class="text-sm text-rose-800"><fmt:message key="property.detail.archive_help" /></p>
                    <button type="submit"
                            class="inline-flex items-center rounded-lg bg-rose-700 px-4 py-2 text-sm font-medium text-white hover:bg-rose-800">
                        <fmt:message key="property.detail.archive_submit" />
                    </button>
                </form>
            </c:when>
            <c:when test="${bien.statut() == 'RESERVE'}">
                <form method="post" action="${ctx}/gestion/biens/${bien.id()}/bail"
                      class="ig-card p-6 space-y-5">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="expectedVersion" value="${fn:escapeXml(bien.version())}" />
                    <h2 class="text-base font-medium text-ink"><fmt:message key="property.lease.heading" /></h2>
                    <p class="text-xs text-ink-secondary"><fmt:message key="property.lease.help" /></p>
                    <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
                        <div class="space-y-1.5"><label for="lease-cand-id" class="block text-sm font-medium text-ink"><c:out value="${lblAssignCand}" /></label>
                            <select id="lease-cand-id" name="candidatureId" required="required" class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm">
                                <option value=""><fmt:message key="property.application.choose" /></option>
                                <c:forEach var="choice" items="${applicationChoices}"><option value="${choice.id()}"><c:out value="${choice.label()}" /></option></c:forEach>
                            </select>
                        </div>
                        <ui:field id="lease-ref" name="reference" label="${lblLeaseRef}" value="" required="true" placeholder="BAIL-2026-01" />
                        <ui:field id="lease-start" name="dateDebut" label="${lblLeaseStart}" type="date" value="" required="true" />
                        <ui:field id="lease-end" name="dateFin" label="${lblLeaseEnd}" type="date" value="" required="true" />
                        <ui:field id="lease-deposit" name="depotGarantie" label="${lblLeaseDeposit}" value="" required="true" placeholder="4000.00" />
                        <ui:field id="lease-rev" name="indiceRevisionPercent" label="${lblLeaseRev}" value="2.50" required="true" />
                    </div>
                    <button type="submit"
                            class="ig-btn-primary">
                        <fmt:message key="property.lease.submit" />
                    </button>
                </form>
            </c:when>
            <c:otherwise>
                <div role="status" class="ig-card p-6 text-sm text-ink-secondary">
                    <fmt:message key="property.detail.readonly_notice" />
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</ui:layout>
