<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="owner.new.title" var="pageTitle" />
<fmt:message key="owner.field.nom" var="lblNom" />
<fmt:message key="owner.field.prenom" var="lblPrenom" />
<fmt:message key="owner.field.email" var="lblEmail" />
<fmt:message key="owner.field.telephone" var="lblTel" />
<fmt:message key="owner.field.iban" var="lblIban" />
<fmt:message key="owner.field.adresse" var="lblAdresse" />
<fmt:message key="owner.field.mandat_ref" var="lblMandatRef" />
<fmt:message key="owner.field.taux" var="lblTaux" />
<fmt:message key="owner.field.date_debut" var="lblDateDebut" />
<fmt:message key="owner.field.date_fin" var="lblDateFin" />

<c:if test="${not empty fieldErrors['nom']}"><fmt:message key="${fieldErrors['nom']}" var="errNom" /></c:if>
<c:if test="${not empty fieldErrors['prenom']}"><fmt:message key="${fieldErrors['prenom']}" var="errPrenom" /></c:if>
<c:if test="${not empty fieldErrors['email']}"><fmt:message key="${fieldErrors['email']}" var="errEmail" /></c:if>
<c:if test="${not empty fieldErrors['telephone']}"><fmt:message key="${fieldErrors['telephone']}" var="errTel" /></c:if>
<c:if test="${not empty fieldErrors['iban']}"><fmt:message key="${fieldErrors['iban']}" var="errIban" /></c:if>
<c:if test="${not empty fieldErrors['adresse']}"><fmt:message key="${fieldErrors['adresse']}" var="errAdresse" /></c:if>
<c:if test="${not empty fieldErrors['mandatReference']}"><fmt:message key="${fieldErrors['mandatReference']}" var="errMandatRef" /></c:if>
<c:if test="${not empty fieldErrors['tauxHonoraires']}"><fmt:message key="${fieldErrors['tauxHonoraires']}" var="errTaux" /></c:if>
<c:if test="${not empty fieldErrors['dateDebut']}"><fmt:message key="${fieldErrors['dateDebut']}" var="errDateDebut" /></c:if>
<c:if test="${not empty fieldErrors['dateFin']}"><fmt:message key="${fieldErrors['dateFin']}" var="errDateFin" /></c:if>

<ui:layout title="${pageTitle}">
    <section class="space-y-6">
        <div>
            <h1 class="text-2xl font-extrabold tracking-tight text-slate-900">
                <fmt:message key="owner.new.title" />
            </h1>
            <p class="mt-1 text-sm text-slate-600"><fmt:message key="owner.new.subtitle" /></p>
        </div>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="form.error.banner" />
                <c:if test="${not empty formErrorDetail}">
                    <p class="mt-1 font-normal"><c:out value="${formErrorDetail}" /></p>
                </c:if>
            </div>
        </c:if>

        <form method="post" action="${ctx}/gestion/proprietaires/nouveau" class="space-y-6">
            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />

            <fieldset class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-4">
                <legend class="px-2 text-base font-bold text-slate-900">
                    <fmt:message key="owner.new.section.owner" />
                </legend>
                <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
                    <ui:field id="owner-nom" name="nom" label="${lblNom}" value="${formValues['nom']}" required="true" error="${errNom}" />
                    <ui:field id="owner-prenom" name="prenom" label="${lblPrenom}" value="${formValues['prenom']}" required="true" error="${errPrenom}" />
                    <ui:field id="owner-email" name="email" label="${lblEmail}" type="email" value="${formValues['email']}" required="true" error="${errEmail}" />
                    <ui:field id="owner-tel" name="telephone" label="${lblTel}" value="${formValues['telephone']}" error="${errTel}" />
                    <ui:field id="owner-iban" name="iban" label="${lblIban}" value="${formValues['iban']}" error="${errIban}" />
                    <ui:field id="owner-adresse" name="adresse" label="${lblAdresse}" value="${formValues['adresse']}" error="${errAdresse}" />
                    <ui:field id="mandate-ref" name="mandatReference" label="${lblMandatRef}" value="${formValues['mandatReference']}" required="true" placeholder="MAND-42" error="${errMandatRef}" />
                    <ui:field id="mandate-taux" name="tauxHonoraires" label="${lblTaux}" value="${formValues['tauxHonoraires']}" required="true" placeholder="8.50" error="${errTaux}" />
                    <ui:field id="mandate-debut" name="dateDebut" label="${lblDateDebut}" type="date" value="${formValues['dateDebut']}" required="true" error="${errDateDebut}" />
                    <ui:field id="mandate-fin" name="dateFin" label="${lblDateFin}" type="date" value="${formValues['dateFin']}" required="true" error="${errDateFin}" />
                </div>
            </fieldset>

            <fieldset class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-4">
                <legend class="px-2 text-base font-bold text-slate-900">
                    <fmt:message key="owner.new.section.property" />
                </legend>
                <ui:propertyFormFields values="${formValues}" errors="${fieldErrors}" propertyTypes="${propertyTypes}" />
            </fieldset>

            <div class="flex flex-wrap items-center gap-3">
                <button type="submit"
                        class="inline-flex items-center rounded-lg bg-indigo-700 px-5 py-2.5 text-sm font-semibold text-white shadow-xs hover:bg-indigo-800">
                    <fmt:message key="owner.new.submit" />
                </button>
                <a href="${ctx}/gestion/proprietaires"
                   class="inline-flex items-center rounded-lg border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-100">
                    <fmt:message key="ui.confirm.cancel" />
                </a>
            </div>
        </form>
    </section>
</ui:layout>
