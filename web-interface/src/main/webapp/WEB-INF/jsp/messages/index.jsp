<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="msg.page.title" var="pageTitle" />
<fmt:message key="msg.residence.title_field" var="lblTitle" />

<ui:layout title="${pageTitle}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
                <h1 class="text-2xl font-extrabold tracking-tight text-slate-900">
                    <fmt:message key="msg.page.title" />
                </h1>
                <p class="mt-1 text-sm text-slate-600"><fmt:message key="msg.page.subtitle" /></p>
            </div>
        </div>

        <div data-live-notifications class="rounded-2xl border border-indigo-200 bg-white p-5 shadow-xs space-y-2">
            <h2 class="text-sm font-bold text-slate-900"><fmt:message key="msg.notif.heading" /></h2>
            <p class="text-xs text-slate-500"><fmt:message key="msg.notif.desc" /></p>
            <ul data-live-notifications-list aria-live="polite" class="space-y-1.5 text-xs"></ul>
        </div>

        <div class="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <section class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-5"
                     <c:if test="${selectedResidenceId != null}">data-ws-residence-id="${selectedResidenceId}"</c:if>>
                <div class="flex flex-wrap items-center justify-between gap-2">
                    <h2 class="text-lg font-bold text-slate-900"><fmt:message key="msg.residence.heading" /></h2>
                    <c:if test="${not empty residences}">
                        <form method="get" action="${ctx}/messages" class="flex items-center gap-2">
                            <select name="residenceId" aria-label="Residence"
                                    class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-800">
                                <c:forEach var="res" items="${residences}">
                                    <option value="${res.id()}" <c:if test="${selectedResidenceId == res.id()}">selected="selected"</c:if>>
                                        <c:out value="${res.nom()}" /> (<c:out value="${res.ville()}" />)
                                    </option>
                                </c:forEach>
                            </select>
                            <button type="submit" class="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                                OK
                            </button>
                        </form>
                    </c:if>
                </div>

                <c:if test="${canPostResidence && selectedResidenceId != null}">
                    <form method="post" action="${ctx}/messages" data-ws-residence-form class="space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
                        <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                        <input type="hidden" name="action" value="postResidence" />
                        <input type="hidden" name="residenceId" value="${selectedResidenceId}" />
                        <ui:field id="res-msg-title" name="titre" label="${lblTitle}" value="" required="true" />
                        <div class="space-y-1">
                            <label for="res-msg-body" class="block text-sm font-semibold text-slate-800"><fmt:message key="msg.residence.body_field" /></label>
                            <textarea id="res-msg-body" name="contenu" rows="2" maxlength="4000" required="required"
                                      class="block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"></textarea>
                        </div>
                        <button type="submit" class="rounded-lg bg-indigo-700 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-800">
                            <fmt:message key="msg.residence.publish" />
                        </button>
                    </form>
                </c:if>

                <div data-residence-feed-list class="space-y-3">
                    <c:choose>
                        <c:when test="${empty residenceMessages}">
                            <p class="text-sm text-slate-500"><fmt:message key="msg.residence.empty" /></p>
                        </c:when>
                        <c:otherwise>
                            <c:forEach var="m" items="${residenceMessages}">
                                <article class="rounded-xl border border-slate-200 bg-slate-50 p-4 space-y-2">
                                    <div class="flex items-start justify-between gap-2">
                                        <div>
                                            <h3 class="text-sm font-bold text-slate-900"><c:out value="${m.titre()}" /></h3>
                                            <p class="text-xs text-slate-500"><c:out value="${m.auteurNom()}" /> &bull; <c:out value="${m.dateEnvoi()}" /></p>
                                        </div>
                                        <span class="rounded-full bg-slate-200 px-2.5 py-0.5 text-xs font-semibold text-slate-800">
                                            <span data-ack-count-for="${m.id()}"><c:out value="${m.nombreAccuses()}" /></span> <fmt:message key="msg.residence.acks" />
                                        </span>
                                    </div>
                                    <p class="text-sm text-slate-700"><c:out value="${m.contenu()}" /></p>
                                    <c:if test="${!m.luParMoi()}">
                                        <form method="post" action="${ctx}/messages">
                                            <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                                            <input type="hidden" name="action" value="ackResidence" />
                                            <input type="hidden" name="residenceId" value="${selectedResidenceId}" />
                                            <input type="hidden" name="messageId" value="${m.id()}" />
                                            <button type="submit" class="rounded-lg border border-emerald-300 bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-800 hover:bg-emerald-100">
                                                <fmt:message key="msg.residence.ack_button" />
                                            </button>
                                        </form>
                                    </c:if>
                                </article>
                            </c:forEach>
                        </c:otherwise>
                    </c:choose>
                </div>
            </section>

            <section class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-5"
                     <c:if test="${selectedBailId != null}">data-ws-bail-id="${selectedBailId}"</c:if>>
                <div class="flex flex-wrap items-center justify-between gap-2">
                    <h2 class="text-lg font-bold text-slate-900"><fmt:message key="msg.chat.heading" /></h2>
                    <c:if test="${not empty leases}">
                        <form method="get" action="${ctx}/messages" class="flex items-center gap-2">
                            <select name="bailId" aria-label="Bail"
                                    class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-800">
                                <c:forEach var="l" items="${leases}">
                                    <option value="${l.bailId()}" <c:if test="${selectedBailId == l.bailId()}">selected="selected"</c:if>>
                                        <c:out value="${l.reference()}" /> (<c:out value="${l.bienReference()}" />)
                                    </option>
                                </c:forEach>
                            </select>
                            <button type="submit" class="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                                OK
                            </button>
                        </form>
                    </c:if>
                </div>

                <c:if test="${selectedBailId != null}">
                    <form method="post" action="${ctx}/messages" data-ws-chat-form class="flex gap-2">
                        <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                        <input type="hidden" name="action" value="sendChat" />
                        <input type="hidden" name="bailId" value="${selectedBailId}" />
                        <input type="text" name="contenu" maxlength="4000" required="required"
                               aria-label="Message"
                               placeholder="<fmt:message key='msg.chat.placeholder' />"
                               class="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-600" />
                        <button type="submit" class="rounded-lg bg-indigo-700 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-800">
                            <fmt:message key="msg.chat.send" />
                        </button>
                    </form>
                </c:if>

                <div data-chat-messages-list class="space-y-2.5">
                    <c:choose>
                        <c:when test="${empty chatPageDto.items()}">
                            <p class="text-sm text-slate-500"><fmt:message key="msg.chat.empty" /></p>
                        </c:when>
                        <c:otherwise>
                            <c:forEach var="cm" items="${chatPageDto.items()}">
                                <div class="rounded-xl border border-slate-200 bg-slate-50 px-4 py-2.5 text-sm">
                                    <div class="flex items-center justify-between text-xs text-slate-500">
                                        <strong class="text-slate-900"><c:out value="${cm.expediteurNom()}" /></strong>
                                        <span><c:out value="${cm.dateEnvoi()}" /></span>
                                    </div>
                                    <p class="mt-1 text-slate-800"><c:out value="${cm.contenu()}" /></p>
                                </div>
                            </c:forEach>
                        </c:otherwise>
                    </c:choose>
                </div>

                <c:if test="${selectedBailId != null && chatPageDto.total() > 0}">
                    <ui:pagination baseUrl="${ctx}/messages?bailId=${selectedBailId}"
                                   page="${chatPageDto.page()}"
                                   pageSize="${chatPageDto.pageSize()}"
                                   total="${chatPageDto.total()}" />
                </c:if>
            </section>
        </div>
    </section>
    <script src="${ctx}/assets/js/messaging.js${not empty applicationScope.assetVersion ? '?v='.concat(fn:escapeXml(applicationScope.assetVersion)) : ''}" defer></script>
</ui:layout>
