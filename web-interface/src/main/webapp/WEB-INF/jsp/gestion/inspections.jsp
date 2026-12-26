<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="inspection.page.title" var="pageTitle" />
<fmt:message key="inspection.field.date" var="lblDate" />
<fmt:message key="inspection.empty.title" var="emptyTitle" />
<fmt:message key="inspection.empty.desc" var="emptyDesc" />
<c:if test="${not empty fieldErrors['dateEdl']}"><fmt:message key="${fieldErrors['dateEdl']}" var="errDate" /></c:if>

<ui:layout title="${pageTitle} #${lease.id()}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
                <h1 class="text-2xl font-extrabold tracking-tight text-slate-900">
                    <fmt:message key="inspection.page.title" /> — <c:out value="${lease.reference()}" />
                </h1>
                <p class="mt-1 text-sm text-slate-600">
                    <fmt:message key="inspection.page.subtitle" />
                    &bull; <ui:badge status="${lease.statut()}" />
                    &bull; <fmt:message key="property.detail.version" />: <c:out value="${lease.version()}" />
                </p>
            </div>
            <a href="${ctx}/gestion/baux/${lease.id()}"
               class="inline-flex items-center self-start rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100">
                <fmt:message key="lease.detail.title" />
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

        <form method="post" action="${ctx}/gestion/baux/${lease.id()}/etats-des-lieux"
              class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-5">
            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
            <input type="hidden" name="expectedBailVersion" value="${fn:escapeXml(formValues['expectedBailVersion'])}" />

            <h2 class="text-base font-bold text-slate-900"><fmt:message key="inspection.create.heading" /></h2>

            <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div class="space-y-1.5">
                    <label for="edl-type" class="block text-sm font-semibold text-slate-800">
                        <fmt:message key="inspection.field.type" />
                    </label>
                    <select id="edl-type" name="typeEdl"
                            class="block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-600">
                        <option value="ENTREE" <c:if test="${empty formValues['typeEdl'] || formValues['typeEdl'] == 'ENTREE'}">selected="selected"</c:if>>ENTREE</option>
                        <option value="SORTIE" <c:if test="${formValues['typeEdl'] == 'SORTIE'}">selected="selected"</c:if>>SORTIE</option>
                    </select>
                </div>
                <ui:field id="edl-date" name="dateEdl" label="${lblDate}" type="date"
                          value="${formValues['dateEdl']}" required="true" error="${errDate}" />
            </div>

            <div class="space-y-1.5">
                <label for="edl-obs" class="block text-sm font-semibold text-slate-800">
                    <fmt:message key="inspection.field.observations" />
                </label>
                <textarea id="edl-obs" name="observations" rows="2" maxlength="5000"
                          class="block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-indigo-600"><c:out value="${formValues['observations']}" /></textarea>
            </div>

            <ui:inspectionLines lines="${lines}" />

            <button type="submit"
                    class="inline-flex items-center rounded-lg bg-indigo-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-800">
                <fmt:message key="inspection.create.submit" />
            </button>
        </form>

        <c:choose>
            <c:when test="${empty inspections}">
                <ui:emptyState title="${emptyTitle}" description="${emptyDesc}" />
            </c:when>
            <c:otherwise>
                <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <c:forEach var="edl" items="${inspections}">
                        <article class="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs flex items-center justify-between gap-4">
                            <div>
                                <div class="flex items-center gap-2">
                                    <h3 class="text-base font-bold text-slate-900">#<c:out value="${edl.id()}" /></h3>
                                    <ui:badge status="${edl.typeEdl()}" />
                                </div>
                                <p class="mt-1 text-sm text-slate-600">
                                    <c:out value="${edl.dateEdl()}" /> &bull; <c:out value="${fn:length(edl.lignes())}" /> ligne(s)
                                </p>
                            </div>
                            <a href="${ctx}/gestion/baux/${lease.id()}/etats-des-lieux/${edl.id()}"
                               class="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                                <fmt:message key="inspection.action.edit" />
                            </a>
                        </article>
                    </c:forEach>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</ui:layout>
