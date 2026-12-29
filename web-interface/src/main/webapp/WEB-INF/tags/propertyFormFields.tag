<%@ tag description="Champs communs de creation de bien immobilier (F-01)" pageEncoding="UTF-8" %>
<%@ attribute name="values" required="true" type="java.util.Map" %>
<%@ attribute name="errors" required="true" type="java.util.Map" %>
<%@ attribute name="propertyTypes" required="false" type="java.util.List" %>
<%@ attribute name="residences" required="false" type="java.util.List" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />

<fmt:message key="property.field.reference" var="lblReference" />
<fmt:message key="property.field.residence_id" var="lblResidenceId" />
<fmt:message key="property.field.rue" var="lblRue" />
<fmt:message key="property.field.ville" var="lblVille" />
<fmt:message key="property.field.quartier" var="lblQuartier" />
<fmt:message key="property.field.code_postal" var="lblCodePostal" />
<fmt:message key="property.field.surface" var="lblSurface" />
<fmt:message key="property.field.nb_pieces" var="lblNbPieces" />
<fmt:message key="property.field.loyer_base" var="lblLoyer" />
<fmt:message key="property.field.charges" var="lblCharges" />
<fmt:message key="property.field.etage" var="lblEtage" />
<fmt:message key="property.field.surface_jardin" var="lblJardin" />
<fmt:message key="property.field.activite" var="lblActivite" />

<c:if test="${not empty errors['reference']}"><fmt:message key="${errors['reference']}" var="errReference" /></c:if>
<c:if test="${not empty errors['type']}"><fmt:message key="${errors['type']}" var="errType" /></c:if>
<c:if test="${not empty errors['residenceId']}"><fmt:message key="${errors['residenceId']}" var="errResidenceId" /></c:if>
<c:if test="${not empty errors['rue']}"><fmt:message key="${errors['rue']}" var="errRue" /></c:if>
<c:if test="${not empty errors['ville']}"><fmt:message key="${errors['ville']}" var="errVille" /></c:if>
<c:if test="${not empty errors['quartier']}"><fmt:message key="${errors['quartier']}" var="errQuartier" /></c:if>
<c:if test="${not empty errors['codePostal']}"><fmt:message key="${errors['codePostal']}" var="errCodePostal" /></c:if>
<c:if test="${not empty errors['surface']}"><fmt:message key="${errors['surface']}" var="errSurface" /></c:if>
<c:if test="${not empty errors['nbPieces']}"><fmt:message key="${errors['nbPieces']}" var="errNbPieces" /></c:if>
<c:if test="${not empty errors['loyerBase']}"><fmt:message key="${errors['loyerBase']}" var="errLoyer" /></c:if>
<c:if test="${not empty errors['charges']}"><fmt:message key="${errors['charges']}" var="errCharges" /></c:if>
<c:if test="${not empty errors['etage']}"><fmt:message key="${errors['etage']}" var="errEtage" /></c:if>
<c:if test="${not empty errors['surfaceJardin']}"><fmt:message key="${errors['surfaceJardin']}" var="errJardin" /></c:if>
<c:if test="${not empty errors['activiteAutorisee']}"><fmt:message key="${errors['activiteAutorisee']}" var="errActivite" /></c:if>

<div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
    <ui:field id="prop-reference" name="reference" label="${lblReference}"
              value="${values['reference']}" required="true" placeholder="APT-42" error="${errReference}" />

    <div class="space-y-1.5">
        <label for="prop-subtype" class="block text-sm font-medium text-ink">
            <fmt:message key="property.field.subtype" /> <span class="text-rose-600" aria-hidden="true">*</span>
        </label>
        <select id="prop-subtype" name="type" data-property-subtype-select
                class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm text-ink">
            <option value="APPARTEMENT" <c:if test="${empty values['type'] || values['type'] == 'APPARTEMENT'}">selected="selected"</c:if>>
                <fmt:message key="property.subtype.APPARTEMENT" />
            </option>
            <option value="MAISON" <c:if test="${values['type'] == 'MAISON'}">selected="selected"</c:if>>
                <fmt:message key="property.subtype.MAISON" />
            </option>
            <option value="LOCAL" <c:if test="${values['type'] == 'LOCAL'}">selected="selected"</c:if>>
                <fmt:message key="property.subtype.LOCAL" />
            </option>
        </select>
        <c:if test="${not empty errType}">
            <p role="alert" class="text-xs font-medium text-rose-700"><c:out value="${errType}" /></p>
        </c:if>
    </div>

    <div class="space-y-1.5">
        <label for="prop-type-bien" class="block text-sm font-medium text-ink">
            <fmt:message key="property.field.type_bien" />
        </label>
        <select id="prop-type-bien" name="typeBienId"
                class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm text-ink">
            <option value=""><fmt:message key="property.field.type_bien_none" /></option>
            <c:forEach var="pt" items="${propertyTypes}">
                <option value="${pt.id()}" <c:if test="${values['typeBienId'] == pt.id().toString()}">selected="selected"</c:if>>
                    <c:out value="${pt.code()}" /> — <c:out value="${pt.libelle()}" />
                </option>
            </c:forEach>
        </select>
    </div>

    <ui:field id="prop-rue" name="rue" label="${lblRue}"
              value="${values['rue']}" required="true" error="${errRue}" />
    <ui:field id="prop-ville" name="ville" label="${lblVille}"
              value="${values['ville']}" required="true" error="${errVille}" />
    <ui:field id="prop-quartier" name="quartier" label="${lblQuartier}"
              value="${values['quartier']}" error="${errQuartier}" />
    <ui:field id="prop-code-postal" name="codePostal" label="${lblCodePostal}"
              value="${values['codePostal']}" error="${errCodePostal}" />
    <div class="space-y-1.5"><label for="prop-residence-id" class="block text-sm font-medium text-ink"><c:out value="${lblResidenceId}" /></label>
        <select id="prop-residence-id" name="residenceId" class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm">
            <option value=""><fmt:message key="property.residence.none" /></option>
            <c:forEach var="res" items="${residences}"><option value="${res.id()}" <c:if test="${values['residenceId'] == res.id().toString()}">selected="selected"</c:if>><c:out value="${res.label()}" /></option></c:forEach>
        </select><c:if test="${not empty errResidenceId}"><p role="alert"><c:out value="${errResidenceId}" /></p></c:if>
    </div>

    <ui:field id="prop-surface" name="surface" label="${lblSurface}"
              value="${values['surface']}" required="true" placeholder="58.50" error="${errSurface}" />
    <ui:field id="prop-nb-pieces" name="nbPieces" label="${lblNbPieces}" type="number" min="1"
              value="${values['nbPieces']}" required="true" placeholder="2" error="${errNbPieces}" />
    <ui:field id="prop-loyer" name="loyerBase" label="${lblLoyer}"
              value="${values['loyerBase']}" required="true" placeholder="4000.00" error="${errLoyer}" />
    <ui:field id="prop-charges" name="charges" label="${lblCharges}"
              value="${values['charges']}" required="true" placeholder="150.00" error="${errCharges}" />
</div>

<div data-subtype-section="APPARTEMENT" class="mt-4 rounded-xl border border-line bg-raised p-4">
    <h3 class="text-sm font-medium text-ink mb-3"><fmt:message key="property.subtype.APPARTEMENT" /></h3>
    <div class="grid grid-cols-1 gap-4 sm:grid-cols-3 items-center">
        <ui:field id="prop-etage" name="etage" label="${lblEtage}" type="number"
                  value="${values['etage']}" error="${errEtage}" />
        <label class="inline-flex items-center gap-2 text-sm font-medium text-ink pt-5">
            <input type="checkbox" name="ascenseur" value="true"
                   <c:if test="${values['ascenseur'] == 'true'}">checked="checked"</c:if>
                   class="h-4 w-4 rounded border-line text-accent" />
            <span><fmt:message key="property.field.ascenseur" /></span>
        </label>
        <label class="inline-flex items-center gap-2 text-sm font-medium text-ink pt-5">
            <input type="checkbox" name="balcon" value="true"
                   <c:if test="${values['balcon'] == 'true'}">checked="checked"</c:if>
                   class="h-4 w-4 rounded border-line text-accent" />
            <span><fmt:message key="property.field.balcon" /></span>
        </label>
    </div>
</div>

<div data-subtype-section="MAISON" class="mt-4 hidden rounded-xl border border-line bg-raised p-4">
    <h3 class="text-sm font-medium text-ink mb-3"><fmt:message key="property.subtype.MAISON" /></h3>
    <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 items-center">
        <ui:field id="prop-jardin" name="surfaceJardin" label="${lblJardin}"
                  value="${values['surfaceJardin']}" error="${errJardin}" />
        <label class="inline-flex items-center gap-2 text-sm font-medium text-ink pt-5">
            <input type="checkbox" name="garage" value="true"
                   <c:if test="${values['garage'] == 'true'}">checked="checked"</c:if>
                   class="h-4 w-4 rounded border-line text-accent" />
            <span><fmt:message key="property.field.garage" /></span>
        </label>
    </div>
</div>

<div data-subtype-section="LOCAL" class="mt-4 hidden rounded-xl border border-line bg-raised p-4">
    <h3 class="text-sm font-medium text-ink mb-3"><fmt:message key="property.subtype.LOCAL" /></h3>
    <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 items-center">
        <ui:field id="prop-activite" name="activiteAutorisee" label="${lblActivite}"
                  value="${values['activiteAutorisee']}" error="${errActivite}" />
        <label class="inline-flex items-center gap-2 text-sm font-medium text-ink pt-5">
            <input type="checkbox" name="vitrine" value="true"
                   <c:if test="${values['vitrine'] == 'true'}">checked="checked"</c:if>
                   class="h-4 w-4 rounded border-line text-accent" />
            <span><fmt:message key="property.field.vitrine" /></span>
        </label>
    </div>
</div>
