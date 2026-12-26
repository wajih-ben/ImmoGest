<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="mandate.list.title" var="pageTitle" />
<fmt:message key="owner.field.mandat_ref" var="lblRef" />
<fmt:message key="owner.field.taux" var="lblTaux" />
<fmt:message key="owner.field.date_debut" var="lblDebut" />
<fmt:message key="owner.field.date_fin" var="lblFin" />

<c:if test="${not empty fieldErrors['reference']}"><fmt:message key="${fieldErrors['reference']}" var="errRef" /></c:if>
<c:if test="${not empty fieldErrors['tauxHonoraires']}"><fmt:message key="${fieldErrors['tauxHonoraires']}" var="errTaux" /></c:if>
<c:if test="${not empty fieldErrors['dateDebut']}"><fmt:message key="${fieldErrors['dateDebut']}" var="errDebut" /></c:if>
<c:if test="${not empty fieldErrors['dateFin']}"><fmt:message key="${fieldErrors['dateFin']}" var="errFin" /></c:if>

<ui:layout title="${pageTitle}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
                <h1 class="text-2xl font-extrabold tracking-tight text-slate-900">
                    <fmt:message key="mandate.list.title" /> #<c:out value="${ownerId}" />
                </h1>
                <c:if test="${not empty mandates}">
                    <p class="mt-1 text-sm text-slate-600">
                        <c:out value="${mandates[0].prenom()}" /> <c:out value="${mandates[0].nom()}" />
                        — <c:out value="${mandates[0].email()}" />
                        <c:if test="${not empty mandates[0].iban()}">
                            &bull; IBAN: <span class="font-mono text-xs"><c:out value="${mandates[0].iban()}" /></span>
                        </c:if>
                    </p>
                </c:if>
            </div>
            <a href="${ctx}/gestion/biens/nouveau?proprietaireId=${ownerId}"
               class="inline-flex items-center self-start rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100">
                <fmt:message key="owner.list.action.add_property" />
            </a>
        </div>

        <div class="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-xs">
            <table class="min-w-full divide-y divide-slate-200 text-left text-sm">
                <thead class="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-600">
                <tr>
                    <th scope="col" class="px-4 py-3.5"><fmt:message key="mandate.list.col.ref" /></th>
                    <th scope="col" class="px-4 py-3.5"><fmt:message key="mandate.list.col.rate" /></th>
                    <th scope="col" class="px-4 py-3.5"><fmt:message key="mandate.list.col.period" /></th>
                    <th scope="col" class="px-4 py-3.5"><fmt:message key="mandate.list.col.status" /></th>
                    <th scope="col" class="px-4 py-3.5 text-right"><fmt:message key="owner.list.col.actions" /></th>
                </tr>
                </thead>
                <tbody class="divide-y divide-slate-100 bg-white">
                <c:forEach var="m" items="${mandates}">
                    <tr>
                        <td class="px-4 py-3.5 font-semibold text-slate-900"><c:out value="${m.mandatReference()}" /></td>
                        <td class="px-4 py-3.5 text-slate-700"><c:out value="${m.tauxHonoraires()}" /> %</td>
                        <td class="px-4 py-3.5 text-slate-700"><c:out value="${m.dateDebut()}" /> &rarr; <c:out value="${m.dateFin()}" /></td>
                        <td class="px-4 py-3.5"><ui:badge status="${m.statut()}" /></td>
                        <td class="px-4 py-3.5 text-right">
                            <a href="${ctx}/gestion/proprietaires/${m.ownerId()}/mandats/${m.mandateId()}"
                               class="inline-flex items-center rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                                <fmt:message key="mandate.list.action.edit" />
                            </a>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </div>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="form.error.banner" />
                <c:if test="${not empty formErrorDetail}">
                    <p class="mt-1 font-normal"><c:out value="${formErrorDetail}" /></p>
                </c:if>
            </div>
        </c:if>

        <form method="post" action="${ctx}/gestion/proprietaires/${ownerId}/mandats"
              class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-4">
            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
            <h2 class="text-base font-bold text-slate-900"><fmt:message key="mandate.list.add_heading" /></h2>
            <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                <ui:field id="new-mandate-ref" name="reference" label="${lblRef}" value="${formValues['reference']}" required="true" error="${errRef}" />
                <ui:field id="new-mandate-taux" name="tauxHonoraires" label="${lblTaux}" value="${formValues['tauxHonoraires']}" required="true" placeholder="8.50" error="${errTaux}" />
                <ui:field id="new-mandate-debut" name="dateDebut" label="${lblDebut}" type="date" value="${formValues['dateDebut']}" required="true" error="${errDebut}" />
                <ui:field id="new-mandate-fin" name="dateFin" label="${lblFin}" type="date" value="${formValues['dateFin']}" required="true" error="${errFin}" />
            </div>
            <button type="submit"
                    class="inline-flex items-center rounded-lg bg-indigo-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-800">
                <fmt:message key="mandate.add.submit" />
            </button>
        </form>
    </section>
</ui:layout>
