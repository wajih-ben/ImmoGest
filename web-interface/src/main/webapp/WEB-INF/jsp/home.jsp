<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<fmt:message key="nav.home" var="pageTitle" />

<ui:layout title="${pageTitle}">
    <section class="relative overflow-hidden rounded-3xl border border-indigo-100 bg-gradient-to-br from-white via-indigo-50/40 to-sky-50/50 p-7 sm:p-12 shadow-sm shadow-indigo-900/5">
        <div class="pointer-events-none absolute -top-20 -right-20 h-64 w-64 rounded-full bg-indigo-200/30 blur-3xl" aria-hidden="true"></div>
        <div class="pointer-events-none absolute -bottom-24 -left-24 h-64 w-64 rounded-full bg-sky-200/25 blur-3xl" aria-hidden="true"></div>

        <div class="relative max-w-3xl">
            <span class="inline-flex items-center gap-1.5 rounded-full border border-indigo-200/80 bg-white/90 px-3.5 py-1 text-xs font-semibold text-indigo-800 shadow-xs">
                <span class="h-1.5 w-1.5 rounded-full bg-indigo-600" aria-hidden="true"></span>
                <fmt:message key="home.hero.badge" />
            </span>
            <h1 class="mt-5 text-3xl sm:text-5xl font-extrabold tracking-tight text-slate-900 leading-tight">
                <fmt:message key="home.hero.title" />
            </h1>
            <p class="mt-4 max-w-2xl text-base sm:text-lg text-slate-600 leading-relaxed">
                <fmt:message key="home.hero.description" />
            </p>

            <div class="mt-8 flex flex-wrap gap-3">
                <a href="${pageContext.request.contextPath}/biens" class="ig-btn-primary">
                    <span><fmt:message key="home.cta.browse" /></span>
                    <svg class="h-4 w-4" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
                        <path fill-rule="evenodd" d="M3 10a.75.75 0 0 1 .75-.75h10.638L10.23 5.29a.75.75 0 1 1 1.04-1.08l5.5 5.25a.75.75 0 0 1 0 1.08l-5.5 5.25a.75.75 0 1 1-1.04-1.08l4.158-3.96H3.75A.75.75 0 0 1 3 10Z" clip-rule="evenodd" />
                    </svg>
                </a>
                <c:if test="${currentUser == null || !currentUser.authenticated()}">
                    <a href="${pageContext.request.contextPath}/connexion" class="ig-btn-secondary">
                        <fmt:message key="home.cta.login" />
                    </a>
                </c:if>
            </div>
        </div>
    </section>

    <section class="mt-8 grid grid-cols-1 gap-6 md:grid-cols-3">
        <article class="ig-card-interactive p-6">
            <span class="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-indigo-50 text-indigo-700 ring-1 ring-indigo-100" aria-hidden="true">
                <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="m21 21-4.35-4.35M17 11a6 6 0 1 1-12 0 6 6 0 0 1 12 0Z" />
                </svg>
            </span>
            <h2 class="mt-4 text-base font-bold text-slate-900"><fmt:message key="home.cards.public.title" /></h2>
            <p class="mt-2 text-sm leading-relaxed text-slate-600"><fmt:message key="home.cards.public.desc" /></p>
        </article>
        <article class="ig-card-interactive p-6">
            <span class="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-emerald-50 text-emerald-700 ring-1 ring-emerald-100" aria-hidden="true">
                <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M3 21h18M5 21V7l7-4 7 4v14M9 9h1m4 0h1M9 13h1m4 0h1m-5 8v-4h4v4" />
                </svg>
            </span>
            <h2 class="mt-4 text-base font-bold text-slate-900"><fmt:message key="home.cards.management.title" /></h2>
            <p class="mt-2 text-sm leading-relaxed text-slate-600"><fmt:message key="home.cards.management.desc" /></p>
        </article>
        <article class="ig-card-interactive p-6">
            <span class="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-sky-50 text-sky-700 ring-1 ring-sky-100" aria-hidden="true">
                <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M8 10h8M8 14h5m-9 6 2.5-2.5H19a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v12a2 2 0 0 0 1 1.732Z" />
                </svg>
            </span>
            <h2 class="mt-4 text-base font-bold text-slate-900"><fmt:message key="home.cards.realtime.title" /></h2>
            <p class="mt-2 text-sm leading-relaxed text-slate-600"><fmt:message key="home.cards.realtime.desc" /></p>
        </article>
    </section>
</ui:layout>
