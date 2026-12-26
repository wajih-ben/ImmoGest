<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="inspection.edit.title" var="pageTitle" />
<fmt:message key="inspection.field.date" var="lblDate" />
<c:if test="${not empty fieldErrors['dateEdl']}"><fmt:message key="${fieldErrors['dateEdl']}" var="errDate" /></c:if>

<ui:layout title="${pageTitle} #${inspection.id()}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
                <div class="flex items-center gap-3">
                    <h1 class="text-2xl font-medium tracking-tight text-ink">
                        <fmt:message key="inspection.edit.title" /> #<c:out value="${inspection.id()}" />
                    </h1>
                    <ui:badge status="${inspection.typeEdl()}" />
                </div>
                <p class="mt-1 text-sm text-ink-secondary">
                    <fmt:message key="lease.detail.title" /> #<c:out value="${inspection.bailId()}" />
                    &bull; <fmt:message key="property.detail.version" />: <c:out value="${inspection.bailVersion()}" />
                </p>
            </div>
            <a href="${ctx}/gestion/baux/${inspection.bailId()}/etats-des-lieux"
               class="ig-btn-secondary self-start">
                <fmt:message key="inspection.page.title" />
            </a>
        </div>

        <c:if test="${hasConflictError}">
            <div role="alert" class="rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm font-medium text-amber-900">
                <fmt:message key="inspection.conflict_banner" />
            </div>
        </c:if>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="form.error.banner" />
                <c:if test="${not empty fieldErrors['lignes']}"><p class="mt-1 font-normal"><fmt:message key="${fieldErrors['lignes']}" /></p></c:if>
                <c:if test="${not empty formErrorDetail}"><p class="mt-1 font-normal"><c:out value="${formErrorDetail}" /></p></c:if>
            </div>
        </c:if>

        <form method="post" action="${ctx}/gestion/baux/${inspection.bailId()}/etats-des-lieux/${inspection.id()}"
              class="ig-card p-6 space-y-5">
            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
            <input type="hidden" name="expectedBailVersion" value="${fn:escapeXml(formValues['expectedBailVersion'])}" />

            <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <ui:field id="edit-edl-date" name="dateEdl" label="${lblDate}" type="date"
                          value="${formValues['dateEdl']}" required="true" error="${errDate}" />
            </div>

            <div class="space-y-1.5">
                <label for="edit-edl-obs" class="block text-sm font-medium text-ink">
                    <fmt:message key="inspection.field.observations" />
                </label>
                <textarea id="edit-edl-obs" name="observations" rows="2" maxlength="5000"
                          class="block w-full rounded-lg border border-line px-3 py-2 text-sm text-ink focus:border-accent"><c:out value="${formValues['observations']}" /></textarea>
            </div>

            <ui:inspectionLines lines="${lines}" />

            <button type="submit"
                    class="ig-btn-primary">
                <fmt:message key="inspection.edit.submit" />
            </button>
        </form>

        <div class="ig-card p-6 flex flex-wrap items-center gap-3">
            <form method="post" action="${ctx}/gestion/baux/${inspection.bailId()}/etats-des-lieux/${inspection.id()}/pdf">
                <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                <button type="submit"
                        class="inline-flex items-center rounded-lg bg-emerald-700 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-800">
                    <fmt:message key="inspection.pdf.generate" />
                </button>
            </form>
            <a href="${ctx}/gestion/documents/edl/${inspection.id()}/pdf"
               class="ig-btn-secondary">
                <fmt:message key="inspection.pdf.download" />
            </a>
        </div>
    </section>
</ui:layout>
