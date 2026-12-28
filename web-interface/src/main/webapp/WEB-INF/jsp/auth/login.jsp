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

<ui:layout title="${pageTitle}" includeClerk="true" page="auth">
    <div class="ig-auth-layout">
        <aside class="ig-auth-story">
            <a href="${ctx}/accueil" class="ig-brand ig-auth-brand" aria-label="ImmoGest"><img src="${ctx}/assets/images/immogest-logo.png" alt="ImmoGest" width="696" height="232" decoding="async" /></a>
            <img class="ig-auth-photo" src="${ctx}/assets/images/architecture-auth.png" alt="" width="1536" height="1536" decoding="async" />
            <div class="ig-auth-story-copy">
                <h2><fmt:message key="auth.side.title" /></h2>
                <p><fmt:message key="auth.side.desc" /></p>
                <ul><li><fmt:message key="auth.side.point1" /></li><li><fmt:message key="auth.side.point2" /></li><li><fmt:message key="auth.side.point3" /></li></ul>
            </div>
        </aside>
        <section class="ig-auth-form" aria-labelledby="auth-title">
            <div class="ig-auth-topbar">
                <a href="${ctx}/biens" class="ig-auth-back"><fmt:message key="auth.side.browse" /></a>
                <form action="${ctx}/langue" method="post" class="ig-language" aria-label="${activeLocale == 'fr' ? 'Langue' : 'Language'}">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <input type="hidden" name="redirect" value="${ctx}/connexion" />
                    <button type="submit" name="lang" value="fr" aria-label="Fran&#231;ais" aria-pressed="${activeLocale == 'fr'}"><fmt:message key="lang.fr" /></button>
                    <button type="submit" name="lang" value="en" aria-label="English" aria-pressed="${activeLocale == 'en'}"><fmt:message key="lang.en" /></button>
                </form>
            </div>
            <a href="${ctx}/accueil" class="ig-brand ig-auth-mobile-brand" aria-label="ImmoGest"><img src="${ctx}/assets/images/immogest-logo.png" alt="ImmoGest" width="696" height="232" decoding="async" /></a>
            <div class="ig-auth-form-content">
            <h1 id="auth-title"><fmt:message key="auth.title" /></h1>
            <p class="ig-auth-subtitle"><fmt:message key="auth.subtitle" /></p>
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
                             class="ig-auth-loading">
                            <svg class="h-5 w-5 animate-spin text-ink-secondary" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                                <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="1.5"></circle>
                                <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 0 1 8-8v3a5 5 0 0 0-5 5H4Z"></path>
                            </svg>
                            <span><fmt:message key="auth.loading_widget" /></span>
                        </div>
                        <div id="ig-demo-role-fill" class="mt-5 border-t border-line pt-4">
                            <p class="text-xs font-medium text-ink-secondary mb-2">
                                <c:choose>
                                    <c:when test="${activeLocale == 'en'}">Test accounts only (dev environment) — quick-fill email:</c:when>
                                    <c:otherwise>Comptes de test uniquement (environnement dev) — remplir l'e-mail :</c:otherwise>
                                </c:choose>
                            </p>
                            <div class="flex flex-wrap gap-1.5">
                                <button type="button" data-demo-email="admin+clerk_test@example.com" class="rounded-lg border border-line bg-raised px-2.5 py-1 text-xs font-medium text-ink hover:border-ink-secondary transition-colors">ADMIN</button>
                                <button type="button" data-demo-email="gestionnaire+clerk_test@example.com" class="rounded-lg border border-line bg-raised px-2.5 py-1 text-xs font-medium text-ink hover:border-ink-secondary transition-colors">GESTIONNAIRE</button>
                                <button type="button" data-demo-email="agent+clerk_test@example.com" class="rounded-lg border border-line bg-raised px-2.5 py-1 text-xs font-medium text-ink hover:border-ink-secondary transition-colors">AGENT_VISITE</button>
                                <button type="button" data-demo-email="technicien+clerk_test@example.com" class="rounded-lg border border-line bg-raised px-2.5 py-1 text-xs font-medium text-ink hover:border-ink-secondary transition-colors">TECHNICIEN</button>
                                <button type="button" data-demo-email="proprietaire+clerk_test@example.com" class="rounded-lg border border-line bg-raised px-2.5 py-1 text-xs font-medium text-ink hover:border-ink-secondary transition-colors">PROPRIETAIRE</button>
                                <button type="button" data-demo-email="comptable+clerk_test@example.com" class="rounded-lg border border-line bg-raised px-2.5 py-1 text-xs font-medium text-ink hover:border-ink-secondary transition-colors">COMPTABLE</button>
                                <button type="button" data-demo-email="locataire+clerk_test@example.com" class="rounded-lg border border-line bg-raised px-2.5 py-1 text-xs font-medium text-ink hover:border-ink-secondary transition-colors">LOCATAIRE</button>
                            </div>
                            <p id="ig-demo-fill-status" class="mt-2 text-xs text-ink-muted min-h-[1rem]"></p>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div role="alert" class="mt-6 rounded-xl border border-amber-300 bg-amber-50 p-4 text-sm text-amber-900">
                            <fmt:message key="auth.clerk_missing" />
                        </div>
                    </c:otherwise>
                </c:choose>
            </div>
            <a class="ig-design-credit ig-auth-credit" href="https://heydamir.design/unslop">Design / unslop / @heydamir</a>
        </section>
    </div>
</ui:layout>
