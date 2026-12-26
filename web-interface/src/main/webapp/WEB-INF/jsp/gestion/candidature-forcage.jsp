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
            <h1 class="text-2xl font-extrabold tracking-tight text-slate-900">
                <fmt:message key="override.page.title" />
            </h1>
            <p class="mt-1 text-sm text-slate-600"><fmt:message key="override.page.subtitle" /></p>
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
                    <span class="font-bold">#<c:out value="${forcedDto.id()}" /> — <fmt:message key="application.field.bien_id" /> #<c:out value="${forcedDto.bienId()}" /></span>
                    <ui:badge status="${forcedDto.statut()}" />
                </div>
                <p><fmt:message key="application.field.income" />: <c:out value="${forcedDto.revenusFoyer()}" /> MAD</p>
            </div>
        </c:if>

        <form method="post" action="${ctx}/gestion/candidatures/forcage"
              data-confirm="${fn:escapeXml(overrideConfirmMsg)}"
              class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-5">
            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />

            <ui:field id="override-candidature-id" name="candidatureId" label="${lblCandidatureId}" type="number" min="1"
                      value="${formValues['candidatureId']}" required="true" error="${errCandidatureId}" />

            <div class="space-y-1.5">
                <label for="override-justification" class="block text-sm font-semibold text-slate-800">
                    <fmt:message key="override.field.justification" /> <span class="text-rose-600" aria-hidden="true">*</span>
                </label>
                <textarea id="override-justification" name="justification" rows="4" maxlength="2000" required="required"
                          class="block w-full rounded-lg border px-3 py-2 text-sm text-slate-900 shadow-xs ${not empty fieldErrors['justification'] ? 'border-rose-500 bg-rose-50/40' : 'border-slate-300 bg-white focus:border-indigo-600'}"><c:out value="${formValues['justification']}" /></textarea>
                <c:if test="${not empty fieldErrors['justification']}">
                    <p role="alert" class="text-xs font-medium text-rose-700"><fmt:message key="${fieldErrors['justification']}" /></p>
                </c:if>
            </div>

            <button type="submit"
                    class="inline-flex items-center rounded-lg bg-amber-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-amber-800">
                <fmt:message key="override.submit" />
            </button>
        </form>
    </section>
</ui:layout>
