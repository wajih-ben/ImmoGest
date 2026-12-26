<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="visit.page.title" var="pageTitle" />
<fmt:message key="visit.field.day" var="lblDay" />
<fmt:message key="visit.field.bien_id" var="lblBienId" />
<fmt:message key="visit.field.candidat_id" var="lblCandidatId" />
<fmt:message key="visit.field.start" var="lblStart" />
<fmt:message key="visit.field.end" var="lblEnd" />
<fmt:message key="visit.field.report" var="lblReport" />
<fmt:message key="visit.cancel.confirm" var="cancelConfirmMsg" />
<fmt:message key="visit.empty.title" var="emptyTitle" />
<fmt:message key="visit.empty.desc" var="emptyDesc" />

<c:if test="${not empty fieldErrors['bienId']}"><fmt:message key="${fieldErrors['bienId']}" var="errBienId" /></c:if>
<c:if test="${not empty fieldErrors['candidatId']}"><fmt:message key="${fieldErrors['candidatId']}" var="errCandidatId" /></c:if>
<c:if test="${not empty fieldErrors['day']}"><fmt:message key="${fieldErrors['day']}" var="errDay" /></c:if>
<c:if test="${not empty fieldErrors['startTime']}"><fmt:message key="${fieldErrors['startTime']}" var="errStart" /></c:if>
<c:if test="${not empty fieldErrors['endTime']}"><fmt:message key="${fieldErrors['endTime']}" var="errEnd" /></c:if>
<c:if test="${not empty fieldErrors['propertyBienId']}"><fmt:message key="${fieldErrors['propertyBienId']}" var="errPropBienId" /></c:if>

<ui:layout title="${pageTitle}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
                <h1 class="text-2xl font-extrabold tracking-tight text-slate-900">
                    <fmt:message key="visit.page.title" />
                </h1>
                <p class="mt-1 text-sm text-slate-600"><fmt:message key="visit.page.subtitle" /></p>
            </div>
            <div class="inline-flex items-center gap-2 self-start rounded-full border px-3.5 py-1.5 text-xs font-semibold ${dailyCount >= dailyLimit ? 'border-rose-300 bg-rose-50 text-rose-800' : 'border-indigo-200 bg-indigo-50 text-indigo-800'}">
                <fmt:message key="visit.daily_quota">
                    <fmt:param value="${dailyCount}" />
                    <fmt:param value="${dailyLimit}" />
                </fmt:message>
            </div>
        </div>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="form.error.banner" />
                <c:if test="${not empty formErrorDetail}">
                    <p class="mt-1 font-normal"><c:out value="${formErrorDetail}" /></p>
                </c:if>
            </div>
        </c:if>

        <div class="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <form method="get" action="${ctx}/agent/visites"
                  class="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4">
                <h2 class="text-base font-bold text-slate-900"><fmt:message key="visit.filter.heading" /></h2>
                <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <ui:field id="filter-day" name="day" label="${lblDay}" type="date"
                              value="${selectedDay}" required="true" />
                    <ui:field id="filter-prop-id" name="propertyBienId" label="${lblBienId}" type="number" min="1"
                              value="${propertyBienId}" placeholder="42" error="${errPropBienId}" />
                </div>
                <button type="submit"
                        class="inline-flex items-center rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-800 hover:bg-slate-100">
                    <fmt:message key="visit.filter.submit" />
                </button>
            </form>

            <form method="post" action="${ctx}/agent/visites"
                  class="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4">
                <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                <h2 class="text-base font-bold text-slate-900"><fmt:message key="visit.create.heading" /></h2>
                <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <ui:field id="create-bien-id" name="bienId" label="${lblBienId}" type="number" min="1"
                              value="${formValues['bienId']}" required="true" error="${errBienId}" />
                    <ui:field id="create-candidat-id" name="candidatId" label="${lblCandidatId}" type="number" min="1"
                              value="${formValues['candidatId']}" required="true" error="${errCandidatId}" />
                    <ui:field id="create-day" name="day" label="${lblDay}" type="date"
                              value="${formValues['day']}" required="true" error="${errDay}" />
                    <div class="grid grid-cols-2 gap-2">
                        <ui:field id="create-start" name="startTime" label="${lblStart}" type="time"
                                  value="${formValues['startTime']}" required="true" error="${errStart}" />
                        <ui:field id="create-end" name="endTime" label="${lblEnd}" type="time"
                                  value="${formValues['endTime']}" required="true" error="${errEnd}" />
                    </div>
                </div>
                <button type="submit"
                        class="inline-flex items-center rounded-lg bg-indigo-700 px-5 py-2 text-sm font-semibold text-white hover:bg-indigo-800">
                    <fmt:message key="visit.create.submit" />
                </button>
            </form>
        </div>

        <c:if test="${not empty propertyBienId}">
            <div class="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-3">
                <h2 class="text-base font-bold text-slate-900">
                    <fmt:message key="visit.property_slots.heading">
                        <fmt:param value="${propertyBienId}" />
                        <fmt:param value="${selectedDay}" />
                    </fmt:message>
                </h2>
                <c:choose>
                    <c:when test="${empty propertySlots}">
                        <p class="text-sm text-slate-600"><fmt:message key="visit.property_slots.none" /></p>
                    </c:when>
                    <c:otherwise>
                        <ul class="grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-3">
                            <c:forEach var="slot" items="${propertySlots}">
                                <li class="flex items-center justify-between rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-2 text-xs">
                                    <span class="font-semibold text-slate-900">
                                        <c:out value="${slot.dateDebut()}" /> &rarr; <c:out value="${slot.dateFin()}" />
                                    </span>
                                    <ui:badge status="${slot.statut()}" />
                                </li>
                            </c:forEach>
                        </ul>
                    </c:otherwise>
                </c:choose>
            </div>
        </c:if>

        <div class="space-y-4">
            <h2 class="text-lg font-bold text-slate-900">
                <fmt:message key="visit.schedule.heading">
                    <fmt:param value="${selectedDay}" />
                </fmt:message>
            </h2>

            <c:choose>
                <c:when test="${empty visits}">
                    <ui:emptyState title="${emptyTitle}" description="${emptyDesc}" />
                </c:when>
                <c:otherwise>
                    <div class="space-y-4">
                        <c:forEach var="visit" items="${visits}">
                            <article class="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4">
                                <div class="flex flex-wrap items-center justify-between gap-3">
                                    <div>
                                        <div class="flex items-center gap-2.5">
                                            <h3 class="text-base font-bold text-slate-900">
                                                #<c:out value="${visit.id()}" /> &bull;
                                                <fmt:message key="visit.card.property" /> #<c:out value="${visit.bienId()}" />
                                            </h3>
                                            <ui:badge status="${visit.statut()}" />
                                        </div>
                                        <p class="mt-1 text-sm text-slate-600">
                                            <c:out value="${visit.dateDebut()}" /> &rarr; <c:out value="${visit.dateFin()}" />
                                            &bull; <fmt:message key="visit.card.candidate" /> #<c:out value="${visit.candidatId()}" />
                                        </p>
                                    </div>

                                    <c:if test="${visit.statut() == 'PLANIFIEE' || visit.statut() == 'CONFIRMEE'}">
                                        <form method="post" action="${ctx}/agent/visites/${visit.id()}/annulation"
                                              data-confirm="${fn:escapeXml(cancelConfirmMsg)}">
                                            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                                            <input type="hidden" name="day" value="${fn:escapeXml(selectedDay)}" />
                                            <button type="submit"
                                                    class="rounded-lg border border-rose-300 bg-rose-50 px-3.5 py-2 text-xs font-semibold text-rose-800 hover:bg-rose-100">
                                                <fmt:message key="visit.action.cancel" />
                                            </button>
                                        </form>
                                    </c:if>
                                </div>

                                <c:if test="${visit.statut() == 'PLANIFIEE' || visit.statut() == 'CONFIRMEE'}">
                                    <div class="grid grid-cols-1 gap-4 border-t border-slate-100 pt-4 lg:grid-cols-2">
                                        <form method="post" action="${ctx}/agent/visites/${visit.id()}/creneau"
                                              class="space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
                                            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                                            <h4 class="text-xs font-bold uppercase tracking-wide text-slate-700">
                                                <fmt:message key="visit.action.reschedule" />
                                            </h4>
                                            <div class="grid grid-cols-1 gap-2 sm:grid-cols-3">
                                                <ui:field id="resched-day-${visit.id()}" name="day" label="${lblDay}" type="date"
                                                          value="${selectedDay}" required="true" />
                                                <ui:field id="resched-start-${visit.id()}" name="startTime" label="${lblStart}" type="time"
                                                          value="11:00" required="true" />
                                                <ui:field id="resched-end-${visit.id()}" name="endTime" label="${lblEnd}" type="time"
                                                          value="11:45" required="true" />
                                            </div>
                                            <button type="submit"
                                                    class="rounded-lg border border-slate-300 bg-white px-3.5 py-1.5 text-xs font-semibold text-slate-800 hover:bg-slate-100">
                                                <fmt:message key="visit.action.reschedule_submit" />
                                            </button>
                                        </form>

                                        <form method="post" action="${ctx}/agent/visites/${visit.id()}/compte-rendu"
                                              class="space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
                                            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                                            <input type="hidden" name="day" value="${fn:escapeXml(selectedDay)}" />
                                            <label for="report-${visit.id()}" class="block text-xs font-bold uppercase tracking-wide text-slate-700">
                                                <c:out value="${lblReport}" />
                                            </label>
                                            <textarea id="report-${visit.id()}" name="compteRendu" rows="2" maxlength="5000" required="required"
                                                      class="block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-600"></textarea>
                                            <button type="submit"
                                                    class="rounded-lg bg-emerald-700 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-800">
                                                <fmt:message key="visit.action.complete_submit" />
                                            </button>
                                        </form>
                                    </div>
                                </c:if>
                            </article>
                        </c:forEach>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </section>
</ui:layout>
