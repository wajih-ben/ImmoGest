<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<fmt:message key="error.500.title" var="pageTitle" />
<fmt:message key="error.500.detail" var="pageDetail" />

<ui:layout title="${pageTitle}">
    <div class="mx-auto max-w-xl py-8">
        <ui:emptyState title="${pageTitle}" description="${pageDetail}" variant="error">
            <a href="${pageContext.request.contextPath}/accueil"
               class="inline-flex items-center rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-800">
                <fmt:message key="error.back_home" />
            </a>
        </ui:emptyState>
    </div>
</ui:layout>
