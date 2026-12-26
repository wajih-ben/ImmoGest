<%@ tag description="Layout commun ImmoGest sans scriptlet avec i18n, navigation par role et Tailwind CSS local" pageEncoding="UTF-8" %>
<%@ attribute name="title" required="true" type="java.lang.String" %>
<%@ attribute name="includeClerk" required="false" type="java.lang.Boolean" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />
<c:set var="assetQuery" value="${not empty applicationScope.assetVersion ? '?v='.concat(fn:escapeXml(applicationScope.assetVersion)) : ''}" />

<!DOCTYPE html>
<html lang="${fn:escapeXml(activeLocale)}">
<head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <title><c:out value="${title}" /> — <fmt:message key="app.name" /></title>
    <link rel="stylesheet" href="${ctx}/assets/css/app.css${assetQuery}" />
</head>
<body data-context-path="${fn:escapeXml(ctx)}" class="min-h-screen flex flex-col bg-slate-50 text-slate-900">
<a href="#main-content"
   class="sr-only focus:not-sr-only focus:absolute focus:top-2 focus:left-2 focus:z-50 focus:rounded-md focus:bg-indigo-700 focus:px-4 focus:py-2 focus:text-sm focus:font-semibold focus:text-white">
    <fmt:message key="app.skip_to_content" />
</a>

<header class="sticky top-0 z-40 border-b border-slate-200/80 bg-white/90 backdrop-blur-md shadow-xs">
    <div class="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <div class="flex h-16 items-center justify-between gap-4">
            <div class="flex items-center gap-6">
                <a href="${ctx}/accueil"
                   class="group flex items-center gap-2.5 rounded-lg text-lg font-bold tracking-tight text-slate-900 hover:text-indigo-700">
                    <span class="inline-flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-indigo-600 to-indigo-800 text-sm font-extrabold text-white shadow-sm shadow-indigo-600/30 transition-transform duration-150 group-hover:scale-105">IG</span>
                    <span><fmt:message key="app.name" /></span>
                </a>

                <nav aria-label="Navigation principale" class="hidden md:flex items-center gap-1 text-sm font-medium">
                    <a href="${ctx}/accueil" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                        <fmt:message key="nav.home" />
                    </a>
                    <a href="${ctx}/biens" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                        <fmt:message key="nav.properties" />
                    </a>

                    <c:if test="${currentUser != null && currentUser.authenticated()}">
                        <c:choose>
                            <c:when test="${currentUser.role() == 'GESTIONNAIRE'}">
                                <a href="${ctx}/gestion/proprietaires" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.owners_list" />
                                </a>
                                <a href="${ctx}/gestion/proprietaires/nouveau" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.owners_new" />
                                </a>
                                <a href="${ctx}/gestion/biens/nouveau" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.properties_new" />
                                </a>
                                <a href="${ctx}/gestion/candidatures/forcage" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.override" />
                                </a>
                                <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.dashboard" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'AGENT_VISITE'}">
                                <a href="${ctx}/agent/visites" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.agent_visits" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'LOCATAIRE'}">
                                <a href="${ctx}/locataire/candidature" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.tenant_application" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'TECHNICIEN'}">
                                <a href="${ctx}/technicien/interventions" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.maintenance" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'PROPRIETAIRE'}">
                                <a href="${ctx}/proprietaire/biens" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.owner_portal" />
                                </a>
                                <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.dashboard" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'COMPTABLE'}">
                                <a href="${ctx}/comptable/loyers" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.accounting" />
                                </a>
                                <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.dashboard" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'ADMIN'}">
                                <a href="${ctx}/admin/utilisateurs" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.admin" />
                                </a>
                                <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                                    <fmt:message key="nav.dashboard" />
                                </a>
                            </c:when>
                        </c:choose>
                        <a href="${ctx}/messages" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100 hover:text-slate-900">
                            <fmt:message key="nav.messages" />
                        </a>
                    </c:if>
                </nav>
            </div>

            <div class="flex items-center gap-3">
                <form action="${ctx}/langue" method="post" class="inline-flex items-center rounded-lg border border-slate-200 bg-slate-100 p-0.5">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="redirect" value="${fn:escapeXml(requestScope['jakarta.servlet.forward.request_uri'] != null ? requestScope['jakarta.servlet.forward.request_uri'] : pageContext.request.requestURI)}" />
                    <button type="submit" name="lang" value="fr"
                            class="rounded-md px-2 py-1 text-xs font-semibold ${activeLocale == 'fr' ? 'bg-white text-indigo-700 shadow-xs' : 'text-slate-600 hover:text-slate-900'}">
                        <fmt:message key="lang.fr" />
                    </button>
                    <button type="submit" name="lang" value="en"
                            class="rounded-md px-2 py-1 text-xs font-semibold ${activeLocale == 'en' ? 'bg-white text-indigo-700 shadow-xs' : 'text-slate-600 hover:text-slate-900'}">
                        <fmt:message key="lang.en" />
                    </button>
                </form>

                <c:choose>
                    <c:when test="${currentUser != null && currentUser.authenticated()}">
                        <div class="hidden sm:flex items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs">
                            <span class="font-semibold text-slate-800"><c:out value="${currentUser.displayName()}" /></span>
                            <span class="inline-flex items-center rounded-full bg-indigo-100 px-2 py-0.5 font-semibold text-indigo-800">
                                <c:out value="${currentUser.role()}" />
                            </span>
                        </div>
                        <form action="${ctx}/deconnexion" method="post" class="hidden sm:block">
                            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                            <button type="submit"
                                    class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                                <fmt:message key="nav.logout" />
                            </button>
                        </form>
                    </c:when>
                    <c:otherwise>
                        <a href="${ctx}/connexion"
                           class="hidden sm:inline-flex items-center rounded-xl bg-gradient-to-b from-indigo-600 to-indigo-700 px-4 py-2 text-xs font-semibold text-white shadow-sm shadow-indigo-600/25 hover:from-indigo-700 hover:to-indigo-800">
                            <fmt:message key="nav.login" />
                        </a>
                    </c:otherwise>
                </c:choose>

                <button type="button"
                        data-mobile-menu-toggle
                        aria-expanded="false"
                        aria-controls="mobile-nav-panel"
                        class="md:hidden inline-flex items-center justify-center rounded-lg border border-slate-300 bg-white p-2 text-slate-700 hover:bg-slate-100">
                    <span class="sr-only"><fmt:message key="nav.menu" /></span>
                    <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                        <path stroke-linecap="round" stroke-linejoin="round" d="M4 6h16M4 12h16M4 18h16" />
                    </svg>
                </button>
            </div>
        </div>

        <div id="mobile-nav-panel" data-mobile-menu-panel class="hidden border-t border-slate-200 py-3 md:hidden">
            <nav aria-label="Navigation mobile" class="flex flex-col gap-1 text-sm font-medium">
                <a href="${ctx}/accueil" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                    <fmt:message key="nav.home" />
                </a>
                <a href="${ctx}/biens" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                    <fmt:message key="nav.properties" />
                </a>
                <c:if test="${currentUser != null && currentUser.authenticated()}">
                    <c:if test="${currentUser.role() == 'GESTIONNAIRE'}">
                        <a href="${ctx}/gestion/proprietaires" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                            <fmt:message key="nav.owners_list" />
                        </a>
                        <a href="${ctx}/gestion/proprietaires/nouveau" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                            <fmt:message key="nav.owners_new" />
                        </a>
                        <a href="${ctx}/gestion/biens/nouveau" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                            <fmt:message key="nav.properties_new" />
                        </a>
                        <a href="${ctx}/gestion/candidatures/forcage" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                            <fmt:message key="nav.override" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'AGENT_VISITE'}">
                        <a href="${ctx}/agent/visites" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                            <fmt:message key="nav.agent_visits" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'LOCATAIRE'}">
                        <a href="${ctx}/locataire/candidature" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                            <fmt:message key="nav.tenant_application" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'TECHNICIEN'}">
                        <a href="${ctx}/technicien/interventions" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                            <fmt:message key="nav.maintenance" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'PROPRIETAIRE'}">
                        <a href="${ctx}/proprietaire/biens" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                            <fmt:message key="nav.owner_portal" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'COMPTABLE'}">
                        <a href="${ctx}/comptable/loyers" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                            <fmt:message key="nav.accounting" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'ADMIN'}">
                        <a href="${ctx}/admin/utilisateurs" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                            <fmt:message key="nav.admin" />
                        </a>
                    </c:if>
                    <a href="${ctx}/messages" class="rounded-md px-3 py-2 text-slate-700 hover:bg-slate-100">
                        <fmt:message key="nav.messages" />
                    </a>
                    <div class="mt-2 flex items-center justify-between border-t border-slate-200 pt-2 px-3">
                        <span class="text-xs font-semibold text-slate-700">
                            <c:out value="${currentUser.displayName()}" /> (<c:out value="${currentUser.role()}" />)
                        </span>
                        <form action="${ctx}/deconnexion" method="post">
                            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                            <button type="submit" class="rounded-md border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700">
                                <fmt:message key="nav.logout" />
                            </button>
                        </form>
                    </div>
                </c:if>
                <c:if test="${currentUser == null || !currentUser.authenticated()}">
                    <a href="${ctx}/connexion" class="mt-2 rounded-md bg-indigo-700 px-3 py-2 text-center font-semibold text-white">
                        <fmt:message key="nav.login" />
                    </a>
                </c:if>
            </nav>
        </div>
    </div>
</header>

<div class="mx-auto w-full max-w-7xl px-4 sm:px-6 lg:px-8 pt-4" aria-live="polite" aria-atomic="true">
    <c:if test="${flashMessage != null}">
        <c:choose>
            <c:when test="${flashMessage.level() == 'success'}">
                <c:set var="flashStyle" value="border-emerald-300 bg-emerald-50 text-emerald-900" />
            </c:when>
            <c:when test="${flashMessage.level() == 'error'}">
                <c:set var="flashStyle" value="border-rose-300 bg-rose-50 text-rose-900" />
            </c:when>
            <c:otherwise>
                <c:set var="flashStyle" value="border-sky-300 bg-sky-50 text-sky-900" />
            </c:otherwise>
        </c:choose>
        <div data-flash-banner role="status"
             class="mb-4 flex items-center justify-between gap-4 rounded-xl border px-4 py-3 text-sm font-medium ${flashStyle}">
            <div>
                <c:if test="${not empty flashMessage.messageKey()}">
                    <fmt:message key="${flashMessage.messageKey()}" />
                </c:if>
                <c:if test="${not empty flashMessage.rawDetail()}">
                    <span class="ml-1 font-normal"><c:out value="${flashMessage.rawDetail()}" /></span>
                </c:if>
            </div>
            <button type="button" data-dismiss-flash aria-label="Fermer"
                    class="rounded-md px-2 py-1 text-xs font-semibold hover:bg-black/5">
                &times;
            </button>
        </div>
    </c:if>
</div>

<main id="main-content" class="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6 lg:px-8">
    <jsp:doBody />
</main>

<dialog data-confirm-dialog aria-labelledby="confirm-dialog-title"
        class="m-auto rounded-2xl border border-slate-200 bg-white p-6 shadow-xl backdrop:bg-slate-900/50 max-w-md w-full">
    <h2 id="confirm-dialog-title" class="text-base font-bold text-slate-900">
        <fmt:message key="ui.confirm.title" />
    </h2>
    <p data-confirm-message class="mt-2 text-sm text-slate-600"></p>
    <div class="mt-6 flex justify-end gap-3">
        <button type="button" data-confirm-cancel
                class="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100">
            <fmt:message key="ui.confirm.cancel" />
        </button>
        <button type="button" data-confirm-proceed
                class="rounded-lg bg-rose-700 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-800">
            <fmt:message key="ui.confirm.proceed" />
        </button>
    </div>
</dialog>

<footer class="mt-auto border-t border-slate-200/80 bg-white/80 backdrop-blur-xs">
    <div class="mx-auto max-w-7xl px-4 py-5 sm:px-6 lg:px-8 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-slate-500">
        <div class="flex items-center gap-2">
            <span class="inline-flex h-5 w-5 items-center justify-center rounded-md bg-indigo-600 text-[10px] font-bold text-white">IG</span>
            <span class="font-medium text-slate-600"><fmt:message key="app.footer.rights" /></span>
        </div>
        <c:if test="${not empty correlationId}">
            <span class="rounded-full border border-slate-200 bg-slate-50 px-2.5 py-0.5 font-mono text-[11px] text-slate-500">ID: <c:out value="${correlationId}" /></span>
        </c:if>
    </div>
</footer>

<script src="${ctx}/assets/js/app.js${assetQuery}" defer></script>
<c:if test="${includeClerk}">
    <script src="${ctx}/assets/js/clerk-auth.js${assetQuery}" defer></script>
</c:if>
</body>
</html>
