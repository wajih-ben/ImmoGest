<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<fmt:message key="nav.home" var="pageTitle" />
<fmt:message key="home.preview.label" var="previewLabel" />

<ui:layout title="${pageTitle}">
    <section class="grid grid-cols-1 items-center gap-10 lg:grid-cols-12 lg:gap-12">
        <div class="lg:col-span-6">
            <p class="text-sm text-ink-secondary"><fmt:message key="home.hero.badge" /></p>
            <h1 class="mt-4 font-display text-4xl font-normal leading-tight tracking-tight text-ink sm:text-5xl">
                <fmt:message key="home.hero.title" />
            </h1>
            <p class="mt-4 max-w-xl text-base leading-relaxed text-ink-secondary sm:text-lg">
                <fmt:message key="home.hero.description" />
            </p>

            <div class="mt-8 flex flex-wrap items-center gap-3">
                <a href="${pageContext.request.contextPath}/biens" class="ig-btn-primary">
                    <fmt:message key="home.cta.browse" />
                </a>
                <c:if test="${currentUser == null || !currentUser.authenticated()}">
                    <a href="${pageContext.request.contextPath}/connexion" class="ig-btn-secondary">
                        <fmt:message key="home.cta.login" />
                    </a>
                </c:if>
            </div>
        </div>

        <aside class="lg:col-span-6" aria-label="${previewLabel}">
            <div class="ig-card overflow-hidden">
                <div class="flex items-center justify-between border-b border-line px-5 py-3">
                    <p class="text-sm text-ink-secondary"><fmt:message key="home.preview.label" /></p>
                    <p class="ig-ref"><fmt:message key="home.preview.ref" /></p>
                </div>
                <div class="space-y-5 p-5">
                    <div>
                        <p class="text-sm text-ink-muted"><fmt:message key="home.preview.type" /></p>
                        <p class="mt-1 text-xl font-medium text-ink"><fmt:message key="home.preview.place" /></p>
                    </div>
                    <dl class="grid grid-cols-3 gap-4 border-t border-line pt-4 text-sm">
                        <div>
                            <dt class="text-ink-muted"><fmt:message key="biens.col.surface" /></dt>
                            <dd class="mt-1 font-medium tabular-nums text-ink"><fmt:message key="home.preview.surface" /></dd>
                        </div>
                        <div>
                            <dt class="text-ink-muted"><fmt:message key="biens.col.rooms" /></dt>
                            <dd class="mt-1 font-medium tabular-nums text-ink"><fmt:message key="home.preview.rooms" /></dd>
                        </div>
                        <div>
                            <dt class="text-ink-muted"><fmt:message key="biens.col.rent" /></dt>
                            <dd class="mt-1 font-medium tabular-nums text-ink"><fmt:message key="home.preview.rent" /></dd>
                        </div>
                    </dl>
                    <p class="text-sm text-ink-secondary"><fmt:message key="home.preview.note" /></p>
                </div>
            </div>
        </aside>
    </section>

    <section class="mt-16 grid grid-cols-1 gap-8 md:grid-cols-3">
        <article>
            <h2 class="text-base font-medium text-ink"><fmt:message key="home.cards.public.title" /></h2>
            <p class="mt-2 text-sm leading-relaxed text-ink-secondary"><fmt:message key="home.cards.public.desc" /></p>
        </article>
        <article>
            <h2 class="text-base font-medium text-ink"><fmt:message key="home.cards.management.title" /></h2>
            <p class="mt-2 text-sm leading-relaxed text-ink-secondary"><fmt:message key="home.cards.management.desc" /></p>
        </article>
        <article>
            <h2 class="text-base font-medium text-ink"><fmt:message key="home.cards.realtime.title" /></h2>
            <p class="mt-2 text-sm leading-relaxed text-ink-secondary"><fmt:message key="home.cards.realtime.desc" /></p>
        </article>
    </section>
</ui:layout>
