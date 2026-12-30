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
                <h1 class="text-2xl font-medium tracking-tight text-ink">
                    <fmt:message key="application.page.title" />
                </h1>
                <p class="mt-1 text-sm text-ink-secondary"><fmt:message key="application.page.subtitle" /></p>
            </div>
            <c:if test="${applicationDto != null}">
                <form method="post" action="${ctx}/locataire/candidature">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="action" value="reset" />
                    <button type="submit"
                            class="ig-btn-secondary-sm">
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
            <div class="ig-card p-6 space-y-3">
                <div class="flex flex-wrap items-center justify-between gap-3">
                    <h2 class="text-base font-medium text-ink">
                        <fmt:message key="application.summary.heading" />
                    </h2>
                    <ui:badge status="${applicationDto.statut()}" />
                </div>
                <dl class="grid grid-cols-1 gap-3 sm:grid-cols-3 text-sm pt-2">
                    <div>
                        <dt class="text-xs font-medium text-ink-muted"><fmt:message key="application.field.bien_id" /></dt>
                        <dd class="font-medium text-ink"><c:out value="${selectedBien.reference()}" /> — <c:out value="${selectedBien.ville()}" /><c:if test="${not empty selectedBien.quartier()}">, <c:out value="${selectedBien.quartier()}" /></c:if></dd>
                    </div>
                    <div>
                        <dt class="text-xs font-medium text-ink-muted"><fmt:message key="application.field.income" /></dt>
                        <dd class="font-medium text-ink"><c:out value="${applicationDto.revenusFoyer()}" /> MAD</dd>
                    </div>
                    <div>
                        <dt class="text-xs font-medium text-ink-muted"><fmt:message key="application.field.has_guarantor" /></dt>
                        <dd class="font-medium text-ink">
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
                      class="ig-card p-6 space-y-5">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="action" value="start" />
                    <h2 class="text-base font-medium text-ink"><fmt:message key="application.step1.heading" /></h2>
                    <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                        <div class="space-y-2">
                            <p class="text-sm font-medium text-ink"><c:out value="${lblBienId}" /> <span class="text-rose-600">*</span></p>
                            <c:choose>
                                <c:when test="${not empty selectedBien}">
                                    <input type="hidden" name="bienId" value="${selectedBien.id()}" />
                                    <p class="rounded-lg border border-line bg-raised px-3 py-2 text-sm"><strong><c:out value="${selectedBien.reference()}" /></strong> — <c:out value="${selectedBien.ville()}" /><c:if test="${not empty selectedBien.quartier()}">, <c:out value="${selectedBien.quartier()}" /></c:if> · <c:out value="${selectedBien.surface()}" /> m² · <c:out value="${selectedBien.loyerBase()}" /> MAD</p>
                                </c:when>
                                <c:otherwise>
                                    <a href="${ctx}/biens" class="ig-btn-secondary"><fmt:message key="application.property.choose" /></a>
                                </c:otherwise>
                            </c:choose>
                            <c:if test="${not empty errBienId}"><p role="alert" class="text-xs font-medium text-rose-700"><c:out value="${errBienId}" /></p></c:if>
                        </div>
                        <ui:field id="app-income" name="revenusFoyer" label="${lblIncome}"
                                  value="${formValues['revenusFoyer']}" required="true" placeholder="12000.00" error="${errIncome}" />
                    </div>
                    <button type="submit" <c:if test="${empty selectedBien}">disabled="disabled"</c:if>
                            class="ig-btn-primary">
                        <fmt:message key="application.step1.submit" />
                    </button>
                </form>
            </c:when>

            <c:when test="${applicationDto.statut() == 'BROUILLON'}">
                <form method="post" action="${ctx}/locataire/candidature"
                      class="ig-card p-6 space-y-5">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="action" value="guarantor" />
                    <h2 class="text-base font-medium text-ink"><fmt:message key="application.step2.heading" /></h2>

                    <label class="inline-flex items-center gap-2.5 text-sm font-medium text-ink">
                        <input type="checkbox" name="aGarant" value="true" data-guarantor-toggle
                               <c:if test="${applicationDto.aGarant() || formValues['aGarant'] == 'true'}">checked="checked"</c:if>
                               class="h-4 w-4 rounded border-line text-accent" />
                        <span><fmt:message key="application.field.has_guarantor" /></span>
                    </label>

                    <div data-guarantor-fields class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                        <ui:field id="app-guarantor-name" name="nomGarant" label="${lblGuarantorName}"
                                  value="${formValues['nomGarant']}" error="${errGuarantorName}" />
                        <ui:field id="app-guarantor-income" name="revenusGarant" label="${lblGuarantorIncome}"
                                  value="${formValues['revenusGarant']}" placeholder="15000.00" error="${errGuarantorIncome}" />
                    </div>

                    <button type="submit"
                            class="ig-btn-secondary">
                        <fmt:message key="application.step2.submit" />
                    </button>
                </form>

                <form method="post" action="${ctx}/locataire/candidature"
                      class="ig-card p-6 space-y-3">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="action" value="submit" />
                    <h2 class="text-base font-medium text-ink"><fmt:message key="application.step3.heading" /></h2>
                    <p class="text-sm text-ink"><fmt:message key="application.step3.desc" /></p>
                    <button type="submit"
                            class="ig-btn-primary">
                        <fmt:message key="application.step3.submit" />
                    </button>
                </form>
            </c:when>
        </c:choose>
    </section>
</ui:layout>
