<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="application.page.title" var="pageTitle" />
<fmt:message key="application.field.bien_id" var="lblBienId" />
<fmt:message key="application.field.income" var="lblIncome" />
<fmt:message key="application.field.guarantor_name" var="lblGuarantorName" />
<fmt:message key="application.field.guarantor_income" var="lblGuarantorIncome" />

<c:if test="${not empty fieldErrors['bienId']}"><fmt:message key="${fieldErrors['bienId']}" var="errBienId" /></c:if>
<c:if test="${not empty fieldErrors['revenusFoyer']}"><fmt:message key="${fieldErrors['revenusFoyer']}" var="errIncome" /></c:if>
<c:if test="${not empty fieldErrors['nomGarant']}"><fmt:message key="${fieldErrors['nomGarant']}" var="errGuarantorName" /></c:if>
<c:if test="${not empty fieldErrors['revenusGarant']}"><fmt:message key="${fieldErrors['revenusGarant']}" var="errGuarantorIncome" /></c:if>

<ui:layout title="${pageTitle}">
    <section class="mx-auto max-w-3xl space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
                <h1 class="text-2xl font-extrabold tracking-tight text-slate-900">
                    <fmt:message key="application.page.title" />
                </h1>
                <p class="mt-1 text-sm text-slate-600"><fmt:message key="application.page.subtitle" /></p>
            </div>
            <c:if test="${applicationDto != null}">
                <form method="post" action="${ctx}/locataire/candidature">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="action" value="reset" />
                    <button type="submit"
                            class="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                        <fmt:message key="application.action.new_session" />
                    </button>
                </form>
            </c:if>
        </div>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="form.error.banner" />
                <c:if test="${not empty formErrorDetail}">
                    <p class="mt-1 font-normal"><c:out value="${formErrorDetail}" /></p>
                </c:if>
            </div>
        </c:if>

        <c:if test="${applicationDto != null}">
            <div class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-3">
                <div class="flex flex-wrap items-center justify-between gap-3">
                    <h2 class="text-base font-bold text-slate-900">
                        <fmt:message key="application.summary.heading" /> #<c:out value="${applicationDto.id()}" />
                    </h2>
                    <ui:badge status="${applicationDto.statut()}" />
                </div>
                <dl class="grid grid-cols-1 gap-3 sm:grid-cols-3 text-sm pt-2">
                    <div>
                        <dt class="text-xs font-medium text-slate-500"><fmt:message key="application.field.bien_id" /></dt>
                        <dd class="font-semibold text-slate-900">#<c:out value="${applicationDto.bienId()}" /></dd>
                    </div>
                    <div>
                        <dt class="text-xs font-medium text-slate-500"><fmt:message key="application.field.income" /></dt>
                        <dd class="font-semibold text-slate-900"><c:out value="${applicationDto.revenusFoyer()}" /> MAD</dd>
                    </div>
                    <div>
                        <dt class="text-xs font-medium text-slate-500"><fmt:message key="application.field.has_guarantor" /></dt>
                        <dd class="font-semibold text-slate-900">
                            <c:choose>
                                <c:when test="${applicationDto.aGarant()}"><fmt:message key="application.yes" /></c:when>
                                <c:otherwise><fmt:message key="application.no" /></c:otherwise>
                            </c:choose>
                        </dd>
                    </div>
                </dl>

                <c:if test="${applicationDto.statut() == 'BLOQUEE_SOLVABILITE'}">
                    <div role="alert" class="mt-3 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-900">
                        <fmt:message key="application.blocked_solvency.notice" />
                    </div>
                </c:if>
            </div>
        </c:if>

        <c:choose>
            <c:when test="${applicationDto == null}">
                <form method="post" action="${ctx}/locataire/candidature"
                      class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-5">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="action" value="start" />
                    <h2 class="text-base font-bold text-slate-900"><fmt:message key="application.step1.heading" /></h2>
                    <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                        <ui:field id="app-bien-id" name="bienId" label="${lblBienId}" type="number" min="1"
                                  value="${formValues['bienId']}" required="true" error="${errBienId}" />
                        <ui:field id="app-income" name="revenusFoyer" label="${lblIncome}"
                                  value="${formValues['revenusFoyer']}" required="true" placeholder="12000.00" error="${errIncome}" />
                    </div>
                    <button type="submit"
                            class="inline-flex items-center rounded-lg bg-indigo-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-800">
                        <fmt:message key="application.step1.submit" />
                    </button>
                </form>
            </c:when>

            <c:when test="${applicationDto.statut() == 'BROUILLON'}">
                <form method="post" action="${ctx}/locataire/candidature"
                      class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-5">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="action" value="guarantor" />
                    <h2 class="text-base font-bold text-slate-900"><fmt:message key="application.step2.heading" /></h2>

                    <label class="inline-flex items-center gap-2.5 text-sm font-semibold text-slate-800">
                        <input type="checkbox" name="aGarant" value="true" data-guarantor-toggle
                               <c:if test="${applicationDto.aGarant() || formValues['aGarant'] == 'true'}">checked="checked"</c:if>
                               class="h-4 w-4 rounded border-slate-300 text-indigo-700" />
                        <span><fmt:message key="application.field.has_guarantor" /></span>
                    </label>

                    <div data-guarantor-fields class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                        <ui:field id="app-guarantor-name" name="nomGarant" label="${lblGuarantorName}"
                                  value="${formValues['nomGarant']}" error="${errGuarantorName}" />
                        <ui:field id="app-guarantor-income" name="revenusGarant" label="${lblGuarantorIncome}"
                                  value="${formValues['revenusGarant']}" placeholder="15000.00" error="${errGuarantorIncome}" />
                    </div>

                    <button type="submit"
                            class="inline-flex items-center rounded-lg border border-slate-300 bg-white px-5 py-2.5 text-sm font-semibold text-slate-800 hover:bg-slate-100">
                        <fmt:message key="application.step2.submit" />
                    </button>
                </form>

                <form method="post" action="${ctx}/locataire/candidature"
                      class="rounded-2xl border border-indigo-200 bg-indigo-50/50 p-6 space-y-3">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="action" value="submit" />
                    <h2 class="text-base font-bold text-indigo-950"><fmt:message key="application.step3.heading" /></h2>
                    <p class="text-sm text-indigo-900"><fmt:message key="application.step3.desc" /></p>
                    <button type="submit"
                            class="inline-flex items-center rounded-lg bg-indigo-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-800">
                        <fmt:message key="application.step3.submit" />
                    </button>
                </form>
            </c:when>
        </c:choose>
    </section>
</ui:layout>
