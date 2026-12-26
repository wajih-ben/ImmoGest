<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<fmt:message key="auth.title" var="pageTitle" />
<fmt:message key="auth.load_error" var="loadErrorMsg" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<ui:layout title="${pageTitle}" includeClerk="true">
    <div class="mx-auto max-w-4xl overflow-hidden rounded-3xl border border-slate-200 bg-white shadow-sm">
        <div class="grid grid-cols-1 lg:grid-cols-12">
            <aside class="lg:col-span-5 bg-indigo-800 bg-gradient-to-br from-indigo-700 via-indigo-800 to-slate-900 p-7 sm:p-9 text-white flex flex-col justify-between gap-8">
                <div>
                    <span class="inline-flex items-center gap-2 rounded-full bg-white/10 px-3 py-1 text-xs font-semibold text-indigo-100 ring-1 ring-inset ring-white/20">
                        <span class="h-1.5 w-1.5 rounded-full bg-emerald-400"></span>
                        <fmt:message key="auth.side.badge" />
                    </span>

                    <h2 class="mt-5 text-2xl font-extrabold tracking-tight leading-snug">
                        <fmt:message key="auth.side.title" />
                    </h2>
                    <p class="mt-3 text-sm leading-relaxed text-indigo-100/90">
                        <fmt:message key="auth.side.desc" />
                    </p>

                    <ul class="mt-6 space-y-3 text-sm text-indigo-50">
                        <li class="flex items-start gap-2.5">
                            <svg class="mt-0.5 h-4 w-4 shrink-0 text-emerald-300" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
                                <path fill-rule="evenodd" d="M16.704 4.153a.75.75 0 0 1 .143 1.052l-8 10.5a.75.75 0 0 1-1.127.075l-4.5-4.5a.75.75 0 0 1 1.06-1.06l3.894 3.893 7.48-9.817a.75.75 0 0 1 1.05-.143Z" clip-rule="evenodd" />
                            </svg>
                            <span><fmt:message key="auth.side.point1" /></span>
                        </li>
                        <li class="flex items-start gap-2.5">
                            <svg class="mt-0.5 h-4 w-4 shrink-0 text-emerald-300" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
                                <path fill-rule="evenodd" d="M16.704 4.153a.75.75 0 0 1 .143 1.052l-8 10.5a.75.75 0 0 1-1.127.075l-4.5-4.5a.75.75 0 0 1 1.06-1.06l3.894 3.893 7.48-9.817a.75.75 0 0 1 1.05-.143Z" clip-rule="evenodd" />
                            </svg>
                            <span><fmt:message key="auth.side.point2" /></span>
                        </li>
                        <li class="flex items-start gap-2.5">
                            <svg class="mt-0.5 h-4 w-4 shrink-0 text-emerald-300" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
                                <path fill-rule="evenodd" d="M16.704 4.153a.75.75 0 0 1 .143 1.052l-8 10.5a.75.75 0 0 1-1.127.075l-4.5-4.5a.75.75 0 0 1 1.06-1.06l3.894 3.893 7.48-9.817a.75.75 0 0 1 1.05-.143Z" clip-rule="evenodd" />
                            </svg>
                            <span><fmt:message key="auth.side.point3" /></span>
                        </li>
                    </ul>
                </div>

                <div class="border-t border-white/15 pt-5">
                    <a href="${ctx}/biens"
                       class="inline-flex items-center gap-2 text-xs font-semibold text-indigo-100 hover:text-white transition-colors">
                        <span><fmt:message key="auth.side.browse" /></span>
                        <span aria-hidden="true">&rarr;</span>
                    </a>
                </div>
            </aside>

            <section class="lg:col-span-7 p-6 sm:p-10 flex flex-col justify-center">
                <div class="border-b border-slate-100 pb-4">
                    <h1 class="text-xl sm:text-2xl font-bold tracking-tight text-slate-900">
                        <fmt:message key="auth.title" />
                    </h1>
                    <p class="mt-1.5 text-sm text-slate-600">
                        <fmt:message key="auth.subtitle" />
                    </p>
                </div>

                <c:choose>
                    <c:when test="${currentUser != null && currentUser.authenticated()}">
                        <div class="mt-6 rounded-xl border border-emerald-200 bg-emerald-50 p-5 text-sm text-emerald-900">
                            <p>
                                <fmt:message key="auth.already_signed_in" />
                                <strong><c:out value="${currentUser.displayName()}" /></strong>
                                (<c:out value="${currentUser.role()}" />).
                            </p>
                            <a href="${ctx}/accueil"
                               class="mt-4 inline-flex items-center rounded-lg bg-emerald-700 px-4 py-2 text-xs font-semibold text-white hover:bg-emerald-800 transition-colors">
                                <fmt:message key="error.back_home" />
                            </a>
                        </div>
                    </c:when>
                    <c:when test="${applicationScope.clerkEnabled}">
                        <div id="clerk-sign-in"
                             data-clerk-publishable-key="${fn:escapeXml(applicationScope.clerkPublishableKey)}"
                             data-redirect-url="${fn:escapeXml(ctx)}/accueil"
                             data-server-authenticated="${currentUser != null && currentUser.authenticated()}"
                             data-load-error="${fn:escapeXml(loadErrorMsg)}"
                             class="mt-6 min-h-56 flex flex-col items-center justify-center gap-3 rounded-xl border border-slate-200 bg-slate-50/70 p-6 text-sm text-slate-500">
                            <svg class="h-6 w-6 animate-spin text-indigo-600" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                                <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3"></circle>
                                <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 0 1 8-8v3a5 5 0 0 0-5 5H4Z"></path>
                            </svg>
                            <span><fmt:message key="auth.loading_widget" /></span>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div role="alert" class="mt-6 rounded-xl border border-amber-300 bg-amber-50 p-4 text-sm text-amber-900">
                            <fmt:message key="auth.clerk_missing" />
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>
        </div>
    </div>
</ui:layout>
