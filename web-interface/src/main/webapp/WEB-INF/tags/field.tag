<%@ tag description="Champ de formulaire accessible avec label, aide et erreur liee" pageEncoding="UTF-8" %>
<%@ attribute name="id" required="true" type="java.lang.String" %>
<%@ attribute name="name" required="true" type="java.lang.String" %>
<%@ attribute name="label" required="true" type="java.lang.String" %>
<%@ attribute name="type" required="false" type="java.lang.String" %>
<%@ attribute name="value" required="false" type="java.lang.String" %>
<%@ attribute name="error" required="false" type="java.lang.String" %>
<%@ attribute name="required" required="false" type="java.lang.Boolean" %>
<%@ attribute name="placeholder" required="false" type="java.lang.String" %>
<%@ attribute name="step" required="false" type="java.lang.String" %>
<%@ attribute name="min" required="false" type="java.lang.String" %>
<%@ attribute name="max" required="false" type="java.lang.String" %>
<%@ attribute name="helpText" required="false" type="java.lang.String" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<c:set var="inputType" value="${empty type ? 'text' : type}" />
<c:set var="hasError" value="${not empty error}" />
<c:set var="errorId" value="${id}-error" />
<c:set var="helpId" value="${id}-help" />

<div class="space-y-1.5">
    <label for="${fn:escapeXml(id)}" class="block text-sm font-semibold text-slate-800">
        <c:out value="${label}" />
        <c:if test="${required}">
            <span class="text-rose-600" aria-hidden="true">*</span>
        </c:if>
    </label>

    <input id="${fn:escapeXml(id)}"
           name="${fn:escapeXml(name)}"
           type="${fn:escapeXml(inputType)}"
           value="${fn:escapeXml(value)}"
           <c:if test="${required}">required="required"</c:if>
           <c:if test="${not empty placeholder}">placeholder="${fn:escapeXml(placeholder)}"</c:if>
           <c:if test="${not empty step}">step="${fn:escapeXml(step)}"</c:if>
           <c:if test="${not empty min}">min="${fn:escapeXml(min)}"</c:if>
           <c:if test="${not empty max}">max="${fn:escapeXml(max)}"</c:if>
           <c:if test="${hasError}">aria-invalid="true" aria-describedby="${fn:escapeXml(errorId)}"</c:if>
           <c:if test="${!hasError && not empty helpText}">aria-describedby="${fn:escapeXml(helpId)}"</c:if>
           class="block w-full rounded-lg border px-3 py-2 text-sm text-slate-900 shadow-xs transition placeholder:text-slate-400 ${hasError ? 'border-rose-500 bg-rose-50/40 focus:border-rose-600' : 'border-slate-300 bg-white focus:border-indigo-600'}" />

    <c:if test="${not empty helpText}">
        <p id="${fn:escapeXml(helpId)}" class="text-xs text-slate-500">
            <c:out value="${helpText}" />
        </p>
    </c:if>

    <c:if test="${hasError}">
        <p id="${fn:escapeXml(errorId)}" role="alert" class="text-xs font-medium text-rose-700">
            <c:out value="${error}" />
        </p>
    </c:if>
</div>
