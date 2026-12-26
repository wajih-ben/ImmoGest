<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<fmt:message key="nav.home" var="pageTitle" />

<ui:layout title="${pageTitle}">
    <section class="rounded-2xl border border-slate-200 bg-white p-6 sm:p-10 shadow-xs">
        <span class="inline-flex items-center rounded-full border border-indigo-200 bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-800">
            <fmt:message key="home.hero.badge" />
        </span>
        <h1 class="mt-4 text-2xl sm:text-4xl font-extrabold tracking-tight text-slate-900">
            <fmt:message key="home.hero.title" />
        </h1>
        <p class="mt-3 max-w-3xl text-sm sm:text-base text-slate-600 leading-relaxed">
            <fmt:message key="home.hero.description" />
        </p>

        <div class="mt-6 flex flex-wrap gap-3">
            <a href="${pageContext.request.contextPath}/biens"
               class="inline-flex items-center rounded-lg bg-indigo-700 px-5 py-2.5 text-sm font-semibold text-white shadow-xs hover:bg-indigo-800">
                <fmt:message key="home.cta.browse" />
            </a>
            <c:if test="${currentUser == null || !currentUser.authenticated()}">
                <a href="${pageContext.request.contextPath}/connexion"
                   class="inline-flex items-center rounded-lg border border-slate-300 bg-white px-5 py-2.5 text-sm font-semibold text-slate-800 hover:bg-slate-100">
                    <fmt:message key="home.cta.login" />
                </a>
            </c:if>
        </div>
    </section>

    <section class="mt-8 grid grid-cols-1 gap-6 md:grid-cols-3">
        <article class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
            <h2 class="text-base font-bold text-slate-900"><fmt:message key="home.cards.public.title" /></h2>
            <p class="mt-2 text-sm text-slate-600"><fmt:message key="home.cards.public.desc" /></p>
        </article>
        <article class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
            <h2 class="text-base font-bold text-slate-900"><fmt:message key="home.cards.management.title" /></h2>
            <p class="mt-2 text-sm text-slate-600"><fmt:message key="home.cards.management.desc" /></p>
        </article>
        <article class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
            <h2 class="text-base font-bold text-slate-900"><fmt:message key="home.cards.realtime.title" /></h2>
            <p class="mt-2 text-sm text-slate-600"><fmt:message key="home.cards.realtime.desc" /></p>
        </article>
    </section>
</ui:layout>
