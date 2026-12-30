<%@ tag description="Layout commun ImmoGest sans scriptlet avec i18n, navigation par role et Tailwind CSS local" pageEncoding="UTF-8" %>
<%@ attribute name="title" required="true" type="java.lang.String" %>
<%@ attribute name="page" required="false" type="java.lang.String" %>
<%@ attribute name="includeClerk" required="false" type="java.lang.Boolean" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />
<fmt:message key="nav.my_account" var="accountDisplayName" />
<c:if test="${currentUser != null && currentUser.authenticated()}">
    <c:choose>
        <c:when test="${not empty currentUser.displayName() && currentUser.displayName() != currentUser.subject()}">
            <c:set var="accountDisplayName" value="${currentUser.displayName()}" />
        </c:when>
        <c:when test="${not empty currentUser.email()}">
            <c:set var="accountDisplayName" value="${currentUser.email()}" />
        </c:when>
    </c:choose>
</c:if>
<c:set var="assetQuery" value="${not empty applicationScope.assetVersion ? '?v='.concat(fn:escapeXml(applicationScope.assetVersion)) : ''}" />

<!DOCTYPE html>
<html lang="${fn:escapeXml(activeLocale)}">
<head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <title><c:out value="${title}" /> — <fmt:message key="app.name" /></title>
    <meta name="theme-color" content="#faf9f6" />
    <link rel="icon" type="image/svg+xml" href="${ctx}/assets/images/favicon.svg" />
    <link rel="stylesheet" href="${ctx}/assets/css/app.css${assetQuery}" />
</head>
<body data-context-path="${fn:escapeXml(ctx)}" data-page="${fn:escapeXml(page)}" class="ig-app min-h-screen flex flex-col bg-paper text-ink ${currentUser != null && currentUser.authenticated() ? 'is-authenticated' : ''}">
<a href="#main-content"
   class="sr-only focus:not-sr-only focus:absolute focus:top-2 focus:left-2 focus:z-50 focus:rounded-md focus:bg-accent focus:px-4 focus:py-2 focus:text-sm focus:font-medium focus:text-white">
    <fmt:message key="app.skip_to_content" />
</a>

<c:if test="${page != 'auth'}">
<header class="ig-header">
    <div class="ig-shell">
        <div class="ig-header-row">
            <div class="ig-header-start">
                <a href="${ctx}/accueil" class="ig-brand" aria-label="ImmoGest"><img src="${ctx}/assets/images/immogest-logo.png" alt="ImmoGest" width="696" height="232" decoding="async" /></a>

                <nav aria-label="Navigation principale" class="ig-desktop-nav">
                    <a href="${ctx}/accueil" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                        <fmt:message key="nav.home" />
                    </a>
                    <a href="${ctx}/biens" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                        <fmt:message key="nav.properties" />
                    </a>

                    <c:if test="${currentUser != null && currentUser.authenticated()}">
                        <c:choose>
                            <c:when test="${currentUser.role() == 'GESTIONNAIRE'}">
                                <a href="${ctx}/gestion/proprietaires" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.owners_list" />
                                </a>
                                <a href="${ctx}/gestion/proprietaires/nouveau" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.owners_new" />
                                </a>
                                <a href="${ctx}/gestion/biens/nouveau" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.properties_new" />
                                </a>
                                <a href="${ctx}/gestion/candidatures/forcage" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.override" />
                                </a>
                                <a href="${ctx}/gestion/delegations" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.delegations" />
                                </a>
                                <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.dashboard" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'AGENT_VISITE'}">
                                <a href="${ctx}/agent/visites" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.agent_visits" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'LOCATAIRE'}">
                                <a href="${ctx}/locataire/mon-logement" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.tenant_home" />
                                </a>
                                <a href="${ctx}/locataire/candidature" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.tenant_application" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'TECHNICIEN'}">
                                <a href="${ctx}/technicien/interventions" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.maintenance" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'PROPRIETAIRE'}">
                                <a href="${ctx}/proprietaire/biens" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.owner_portal" />
                                </a>
                                <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.dashboard" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'COMPTABLE'}">
                                <a href="${ctx}/comptable/loyers" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.accounting" />
                                </a>
                                <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.dashboard" />
                                </a>
                            </c:when>
                            <c:when test="${currentUser.role() == 'ADMIN'}">
                                <a href="${ctx}/admin/utilisateurs" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.admin" />
                                </a>
                                <a href="${ctx}/admin/delegations" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.delegations" />
                                </a>
                                <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                                    <fmt:message key="nav.dashboard" />
                                </a>
                            </c:when>
                        </c:choose>
                        <a href="${ctx}/messages" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised hover:text-ink">
                            <fmt:message key="nav.messages" />
                        </a>
                    </c:if>
                </nav>
            </div>

            <div class="ig-header-actions">
                <form action="${ctx}/langue" method="post" class="ig-language" aria-label="${activeLocale == 'fr' ? 'Langue' : 'Language'}">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="redirect" value="${fn:escapeXml(requestScope['jakarta.servlet.forward.request_uri'] != null ? requestScope['jakarta.servlet.forward.request_uri'] : pageContext.request.requestURI)}" />
                    <button type="submit" name="lang" value="fr"
                            aria-label="Français" aria-pressed="${activeLocale == 'fr'}">
                        <fmt:message key="lang.fr" />
                    </button>
                    <button type="submit" name="lang" value="en"
                            aria-label="English" aria-pressed="${activeLocale == 'en'}">
                        <fmt:message key="lang.en" />
                    </button>
                </form>

                <c:choose>
                    <c:when test="${currentUser != null && currentUser.authenticated()}">
                        <div class="hidden sm:flex items-center gap-2.5 border-l border-line pl-4 text-xs text-ink-secondary">
                            <span class="font-medium text-ink"><c:out value="${accountDisplayName}" /></span>
                            <span class="ig-ref rounded bg-raised px-2 py-0.5"><c:out value="${currentUser.role()}" /></span>
                        </div>
                        <form action="${ctx}/deconnexion" method="post" data-clerk-logout class="hidden sm:block border-l border-line pl-4">
                            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                            <button type="submit"
                                    class="rounded-lg px-3 py-1.5 text-sm text-ink-secondary hover:bg-raised hover:text-ink">
                                <fmt:message key="nav.logout" />
                            </button>
                        </form>
                    </c:when>
                    <c:otherwise>
                        <a href="${ctx}/connexion"
                           class="ig-header-login">
                            <fmt:message key="nav.login" />
                        </a>
                    </c:otherwise>
                </c:choose>

                <button type="button"
                        data-mobile-menu-toggle
                        aria-expanded="false"
                        aria-controls="mobile-nav-panel"
                        class="ig-menu-button">
                    <span class="sr-only"><fmt:message key="nav.menu" /></span>
                    <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" aria-hidden="true">
                        <path stroke-linecap="round" stroke-linejoin="round" d="M4 6h16M4 12h16M4 18h16" />
                    </svg>
                </button>
            </div>
        </div>

        <div id="mobile-nav-panel" data-mobile-menu-panel class="ig-mobile-panel hidden">
            <nav aria-label="Navigation mobile" class="flex flex-col gap-1 text-sm">
                <a href="${ctx}/accueil" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                    <fmt:message key="nav.home" />
                </a>
                <a href="${ctx}/biens" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                    <fmt:message key="nav.properties" />
                </a>
                <c:if test="${currentUser != null && currentUser.authenticated()}">
                    <c:if test="${currentUser.role() == 'GESTIONNAIRE'}">
                        <a href="${ctx}/gestion/proprietaires" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.owners_list" />
                        </a>
                        <a href="${ctx}/gestion/proprietaires/nouveau" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.owners_new" />
                        </a>
                        <a href="${ctx}/gestion/biens/nouveau" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.properties_new" />
                        </a>
                        <a href="${ctx}/gestion/candidatures/forcage" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.override" />
                        </a>
                        <a href="${ctx}/gestion/delegations" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.delegations" />
                        </a>
                        <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.dashboard" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'AGENT_VISITE'}">
                        <a href="${ctx}/agent/visites" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.agent_visits" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'LOCATAIRE'}">
                        <a href="${ctx}/locataire/mon-logement" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.tenant_home" />
                        </a>
                        <a href="${ctx}/locataire/candidature" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.tenant_application" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'TECHNICIEN'}">
                        <a href="${ctx}/technicien/interventions" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.maintenance" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'PROPRIETAIRE'}">
                        <a href="${ctx}/proprietaire/biens" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.owner_portal" />
                        </a>
                        <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.dashboard" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'COMPTABLE'}">
                        <a href="${ctx}/comptable/loyers" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.accounting" />
                        </a>
                        <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.dashboard" />
                        </a>
                    </c:if>
                    <c:if test="${currentUser.role() == 'ADMIN'}">
                        <a href="${ctx}/admin/utilisateurs" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.admin" />
                        </a>
                        <a href="${ctx}/admin/delegations" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.delegations" />
                        </a>
                        <a href="${ctx}/dashboard" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                            <fmt:message key="nav.dashboard" />
                        </a>
                    </c:if>
                    <a href="${ctx}/messages" class="rounded-md px-3 py-2 text-ink-secondary hover:bg-raised">
                        <fmt:message key="nav.messages" />
                    </a>
                    <div class="mt-2 flex items-center justify-between border-t border-line pt-2 px-3">
                        <span class="text-xs font-medium text-ink">
                            <c:out value="${accountDisplayName}" /> (<c:out value="${currentUser.role()}" />)
                        </span>
                        <form action="${ctx}/deconnexion" method="post" data-clerk-logout>
                            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                            <button type="submit" class="rounded-md px-2.5 py-1 text-xs font-medium text-ink-secondary">
                                <fmt:message key="nav.logout" />
                            </button>
                        </form>
                    </div>
                </c:if>
                <c:if test="${currentUser == null || !currentUser.authenticated()}">
                    <a href="${ctx}/connexion" class="mt-2 rounded-md px-3 py-2 text-ink">
                        <fmt:message key="nav.login" />
                    </a>
                </c:if>
            </nav>
        </div>
    </div>
</header>
</c:if>

<c:if test="${flashMessage != null}">
<div class="ig-shell ig-flashes" aria-live="polite" aria-atomic="true">
    <c:if test="${flashMessage != null}">
        <c:choose>
            <c:when test="${flashMessage.level() == 'success'}">
                <c:set var="flashStyle" value="border-emerald-300 bg-emerald-50 text-emerald-900" />
            </c:when>
            <c:when test="${flashMessage.level() == 'error'}">
                <c:set var="flashStyle" value="border-rose-300 bg-rose-50 text-rose-900" />
            </c:when>
            <c:otherwise>
                <c:set var="flashStyle" value="border-line bg-raised text-ink" />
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
                    class="rounded-md px-2 py-1 text-xs font-medium hover:bg-black/5">
                &times;
            </button>
        </div>
    </c:if>
</div>

</c:if>

<main id="main-content" class="ig-main">
    <jsp:doBody />
</main>

<dialog data-confirm-dialog aria-labelledby="confirm-dialog-title"
        class="m-auto rounded-2xl border border-line bg-card p-6 shadow-xl backdrop:bg-ink/50 max-w-md w-full">
    <h2 id="confirm-dialog-title" class="text-base font-medium text-ink">
        <fmt:message key="ui.confirm.title" />
    </h2>
    <p data-confirm-message class="mt-2 text-sm text-ink-secondary"></p>
    <div class="mt-6 flex justify-end gap-3">
        <button type="button" data-confirm-cancel
                class="rounded-lg border border-line bg-card px-4 py-2 text-sm font-medium text-ink hover:bg-raised">
            <fmt:message key="ui.confirm.cancel" />
        </button>
        <button type="button" data-confirm-proceed
                class="rounded-lg bg-rose-700 px-4 py-2 text-sm font-medium text-white hover:bg-rose-800">
            <fmt:message key="ui.confirm.proceed" />
        </button>
    </div>
</dialog>

<c:if test="${page != 'auth'}">
<footer class="ig-footer">
    <div class="ig-shell ig-footer-inner">
        <span><fmt:message key="app.footer.rights" /></span>
        <a class="ig-design-credit" href="https://heydamir.design/unslop">Design / unslop / @heydamir</a>
        <c:if test="${not empty correlationId}">
            <details class="ig-support-ref"><summary><fmt:message key="app.support_reference" /></summary><span><c:out value="${correlationId}" /></span></details>
        </c:if>
    </div>
</footer>
</c:if>

<script src="${ctx}/assets/js/app.js${assetQuery}" defer></script>
<c:if test="${includeClerk}">
    <script src="${ctx}/assets/js/clerk-locales.js${assetQuery}" defer></script>
    <script src="${ctx}/assets/js/clerk-auth.js${assetQuery}" defer></script>
</c:if>
<c:if test="${!includeClerk && applicationScope.clerkEnabled && currentUser != null && currentUser.authenticated()}">
    <div id="clerk-session-keepalive" data-clerk-publishable-key="${fn:escapeXml(applicationScope.clerkPublishableKey)}" hidden></div>
    <script src="${ctx}/assets/js/clerk-auth.js${assetQuery}" defer></script>
</c:if>
</body>
</html>
