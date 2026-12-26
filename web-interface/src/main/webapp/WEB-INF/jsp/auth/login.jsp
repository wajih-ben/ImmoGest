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
    <div class="mx-auto max-w-4xl overflow-hidden rounded-2xl border border-line bg-card">
        <div class="grid grid-cols-1 lg:grid-cols-12">
            <aside class="flex flex-col justify-between gap-8 bg-raised p-7 sm:p-8 lg:col-span-5">
                <div>
                    <p class="text-sm text-ink-secondary"><fmt:message key="auth.side.badge" /></p>
                    <h2 class="mt-4 font-display text-3xl font-normal leading-snug text-ink">
                        <fmt:message key="auth.side.title" />
                    </h2>
                    <p class="mt-3 text-sm leading-relaxed text-ink-secondary">
                        <fmt:message key="auth.side.desc" />
                    </p>

                    <ul class="mt-6 space-y-3 text-sm text-ink">
                        <li class="flex items-start gap-2.5">
                            <span class="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-accent" aria-hidden="true"></span>
                            <span><fmt:message key="auth.side.point1" /></span>
                        </li>
                        <li class="flex items-start gap-2.5">
                            <span class="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-accent" aria-hidden="true"></span>
                            <span><fmt:message key="auth.side.point2" /></span>
                        </li>
                        <li class="flex items-start gap-2.5">
                            <span class="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-accent" aria-hidden="true"></span>
                            <span><fmt:message key="auth.side.point3" /></span>
                        </li>
                    </ul>
                </div>

                <div class="border-t border-line pt-5">
                    <a href="${ctx}/biens" class="text-sm text-ink-secondary hover:text-ink">
                        <fmt:message key="auth.side.browse" />
                    </a>
                </div>
            </aside>

            <section class="flex flex-col justify-center p-6 sm:p-10 lg:col-span-7">
                <div class="border-b border-line pb-4">
                    <h1 class="text-2xl font-medium tracking-tight text-ink">
                        <fmt:message key="auth.title" />
                    </h1>
                    <p class="mt-1.5 text-sm text-ink-secondary">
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
                            <a href="${ctx}/accueil" class="ig-btn-primary mt-4">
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
                             class="mt-6 flex min-h-56 flex-col items-center justify-center gap-3 rounded-xl border border-line bg-paper p-6 text-sm text-ink-muted">
                            <svg class="h-5 w-5 animate-spin text-ink-secondary" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                                <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="1.5"></circle>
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
