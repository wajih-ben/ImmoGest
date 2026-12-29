<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="property.new.title" var="pageTitle" />
<fmt:message key="property.field.mandate_id" var="lblMandateId" />
<c:if test="${not empty fieldErrors['mandatId']}"><fmt:message key="${fieldErrors['mandatId']}" var="errMandateId" /></c:if>

<ui:layout title="${pageTitle}">
    <section class="space-y-6">
        <div>
            <h1 class="text-2xl font-medium tracking-tight text-ink">
                <fmt:message key="property.new.title" />
            </h1>
            <p class="mt-1 text-sm text-ink-secondary"><fmt:message key="property.new.subtitle" /></p>
        </div>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="form.error.banner" />
                <c:if test="${not empty formErrorDetail}">
                    <p class="mt-1 font-normal"><c:out value="${formErrorDetail}" /></p>
                </c:if>
            </div>
        </c:if>

        <form method="post" action="${ctx}/gestion/biens/nouveau"
              class="ig-card p-6 space-y-5">
            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />

            <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div class="space-y-1.5">
                    <label for="prop-owner" class="block text-sm font-medium text-ink">
                        <fmt:message key="property.field.owner" /> <span class="text-rose-600" aria-hidden="true">*</span>
                    </label>
                    <select id="prop-owner" name="proprietaireId" required="required"
                            class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm text-ink focus:border-accent">
                        <option value=""><fmt:message key="property.field.owner_select" /></option>
                        <c:forEach var="owner" items="${owners}">
                            <option value="${owner.id()}" <c:if test="${formValues['proprietaireId'] == owner.id().toString()}">selected="selected"</c:if>>
                                <c:out value="${owner.prenom()}" /> <c:out value="${owner.nom()}" /> (<c:out value="${owner.email()}" />)
                            </option>
                        </c:forEach>
                    </select>
                    <c:if test="${not empty fieldErrors['proprietaireId']}">
                        <p role="alert" class="text-xs font-medium text-rose-700"><fmt:message key="${fieldErrors['proprietaireId']}" /></p>
                    </c:if>
                </div>

                <div class="space-y-1.5"><label for="prop-mandate-id" class="block text-sm font-medium text-ink"><c:out value="${lblMandateId}" /></label>
                    <select id="prop-mandate-id" name="mandatId" class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm">
                        <option value=""><fmt:message key="property.mandate.none" /></option>
                        <c:forEach var="mandate" items="${mandates}"><option value="${mandate.id()}" <c:if test="${formValues['mandatId'] == mandate.id().toString()}">selected="selected"</c:if>><c:out value="${mandate.label()}" /></option></c:forEach>
                    </select><c:if test="${not empty errMandateId}"><p role="alert"><c:out value="${errMandateId}" /></p></c:if>
                </div>
            </div>

            <ui:propertyFormFields values="${formValues}" errors="${fieldErrors}" propertyTypes="${propertyTypes}" residences="${residences}" />

            <ui:propertyAiAssist endpoint="${ctx}/gestion/biens/ai-assist" rentInputId="prop-loyer" />

            <div class="flex flex-wrap items-center gap-3 pt-2">
                <button type="submit"
                        class="ig-btn-primary">
                    <fmt:message key="property.new.submit" />
                </button>
                <a href="${ctx}/gestion/proprietaires"
                   class="ig-btn-secondary">
                    <fmt:message key="ui.confirm.cancel" />
                </a>
            </div>
        </form>
    </section>
</ui:layout>
