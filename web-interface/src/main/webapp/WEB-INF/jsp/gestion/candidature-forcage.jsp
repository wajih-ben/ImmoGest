<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="override.page.title" var="pageTitle" />
<fmt:message key="override.field.candidature_id" var="lblCandidatureId" />
<fmt:message key="override.confirm" var="overrideConfirmMsg" />

<c:if test="${not empty fieldErrors['candidatureId']}"><fmt:message key="${fieldErrors['candidatureId']}" var="errCandidatureId" /></c:if>

<ui:layout title="${pageTitle}">
    <section class="mx-auto max-w-2xl space-y-6">
        <div>
            <h1 class="text-2xl font-medium tracking-tight text-ink">
                <fmt:message key="override.page.title" />
            </h1>
            <p class="mt-1 text-sm text-ink-secondary"><fmt:message key="override.page.subtitle" /></p>
        </div>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="form.error.banner" />
                <c:if test="${not empty formErrorDetail}">
                    <p class="mt-1 font-normal"><c:out value="${formErrorDetail}" /></p>
                </c:if>
            </div>
        </c:if>

        <c:if test="${forcedDto != null}">
            <div class="rounded-2xl border border-emerald-200 bg-emerald-50 p-5 space-y-2 text-sm text-emerald-950">
                <div class="flex items-center justify-between">
                    <span class="font-medium"><fmt:message key="override.flash.forced" /></span>
                    <ui:badge status="${forcedDto.statut()}" />
                </div>
                <p><fmt:message key="application.field.income" />: <c:out value="${forcedDto.revenusFoyer()}" /> MAD</p>
            </div>
        </c:if>

        <form method="post" action="${ctx}/gestion/candidatures/forcage"
              data-confirm="${fn:escapeXml(overrideConfirmMsg)}"
              class="ig-card p-6 space-y-5">
            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />

            <div class="space-y-1.5"><label for="override-candidature-id" class="block text-sm font-medium text-ink"><c:out value="${lblCandidatureId}" /></label>
                <select id="override-candidature-id" name="candidatureId" required="required" class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm">
                    <option value=""><fmt:message key="property.application.choose" /></option>
                    <c:forEach var="choice" items="${blockedApplications}"><option value="${choice.id()}" <c:if test="${formValues['candidatureId'] == choice.id().toString()}">selected="selected"</c:if>><c:out value="${choice.label()}" /></option></c:forEach>
                </select><c:if test="${not empty errCandidatureId}"><p role="alert"><c:out value="${errCandidatureId}" /></p></c:if>
            </div>

            <div class="space-y-1.5">
                <label for="override-justification" class="block text-sm font-medium text-ink">
                    <fmt:message key="override.field.justification" /> <span class="text-rose-600" aria-hidden="true">*</span>
                </label>
                <textarea id="override-justification" name="justification" rows="4" maxlength="2000" required="required"
                          class="block w-full rounded-lg border px-3 py-2 text-sm text-ink ${not empty fieldErrors['justification'] ? 'border-rose-500 bg-rose-50/40' : 'border-line bg-card focus:border-accent'}"><c:out value="${formValues['justification']}" /></textarea>
                <c:if test="${not empty fieldErrors['justification']}">
                    <p role="alert" class="text-xs font-medium text-rose-700"><fmt:message key="${fieldErrors['justification']}" /></p>
                </c:if>
            </div>

            <button type="submit"
                    class="inline-flex items-center rounded-lg bg-amber-700 px-5 py-2.5 text-sm font-medium text-white hover:bg-amber-800">
                <fmt:message key="override.submit" />
            </button>
        </form>
    </section>
</ui:layout>
