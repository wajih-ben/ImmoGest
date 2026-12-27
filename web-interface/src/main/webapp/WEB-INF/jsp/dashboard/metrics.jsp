<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setBundle basename="i18n.messages" />
<section aria-labelledby="e3-metrics-heading" class="ig-card p-6 space-y-4">
                    <h2 id="e3-metrics-heading" class="text-base font-medium text-ink"><fmt:message key="dash.e3.title" /></h2>
                    <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
                        <article class="rounded-xl border border-line bg-raised p-4">
                            <p class="text-xs font-medium text-ink-muted"><fmt:message key="dash.e3.interventions" /></p>
                            <p class="mt-1 text-2xl font-medium text-ink">
                                <c:choose>
                                    <c:when test="${e3Summary.interventions().available()}"><c:out value="${e3Summary.interventions().totalCount()}" /></c:when>
                                    <c:otherwise><span class="text-sm font-medium text-ink-muted"><fmt:message key="dash.e3.unavailable" /></span></c:otherwise>
                                </c:choose>
                            </p>
                        </article>
                        <article class="rounded-xl border border-line bg-raised p-4">
                            <p class="text-xs font-medium text-ink-muted"><fmt:message key="dash.e3.incidents" /></p>
                            <p class="mt-1 text-2xl font-medium text-ink">
                                <c:choose>
                                    <c:when test="${e3Summary.incidents().available()}"><c:out value="${e3Summary.incidents().totalCount()}" /></c:when>
                                    <c:otherwise><span class="text-sm font-medium text-ink-muted"><fmt:message key="dash.e3.unavailable" /></span></c:otherwise>
                                </c:choose>
                            </p>
                        </article>
                        <article class="rounded-xl border border-line bg-raised p-4">
                            <p class="text-xs font-medium text-ink-muted"><fmt:message key="dash.e3.rents" /></p>
                            <p class="mt-1 text-2xl font-medium text-ink">
                                <c:choose>
                                    <c:when test="${e3Summary.rentSchedules().available()}"><c:out value="${e3Summary.rentSchedules().totalCount()}" /></c:when>
                                    <c:otherwise><span class="text-sm font-medium text-ink-muted"><fmt:message key="dash.e3.unavailable" /></span></c:otherwise>
                                </c:choose>
                            </p>
                        </article>
                    </div>
                </section>
