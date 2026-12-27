<%@ tag description="Pagination accessible basee sur index 0" pageEncoding="UTF-8" %>
<%@ attribute name="baseUrl" required="true" type="java.lang.String" %>
<%@ attribute name="page" required="true" type="java.lang.Integer" %>
<%@ attribute name="pageSize" required="true" type="java.lang.Integer" %>
<%@ attribute name="total" required="true" type="java.lang.Long" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<fmt:setLocale value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setBundle basename="i18n.messages" />

<c:set var="effectiveSize" value="${pageSize > 0 ? pageSize : 20}" />
<c:set var="totalPages" value="${total <= 0 ? 1 : ((total + effectiveSize - 1) - ((total + effectiveSize - 1) % effectiveSize)) / effectiveSize}" />
<c:set var="hasPrev" value="${page > 0}" />
<c:set var="hasNext" value="${(page + 1) * effectiveSize < total}" />
<c:set var="separator" value="${fn:contains(baseUrl, '?') ? '&' : '?'}" />

<nav aria-label="Pagination" class="mt-6 flex flex-col items-center justify-between gap-3 border-t border-line pt-4 sm:flex-row">
    <p class="text-sm text-ink-secondary">
        <fmt:message key="ui.pagination.summary">
            <fmt:param value="${page + 1}" />
            <fmt:param value="${totalPages}" />
            <fmt:param value="${total}" />
        </fmt:message>
    </p>
    <div class="flex items-center gap-2">
        <c:choose>
            <c:when test="${hasPrev}">
                <a href="${fn:escapeXml(baseUrl)}${separator}page=${page - 1}&amp;pageSize=${effectiveSize}"
                   class="rounded-lg border border-line bg-card px-3.5 py-2 text-sm font-medium text-ink hover:bg-raised">
                    <fmt:message key="ui.pagination.prev" />
                </a>
            </c:when>
            <c:otherwise>
                <span aria-disabled="true"
                      class="rounded-lg border border-line bg-raised px-3.5 py-2 text-sm font-medium text-ink-muted">
                    <fmt:message key="ui.pagination.prev" />
                </span>
            </c:otherwise>
        </c:choose>

        <c:choose>
            <c:when test="${hasNext}">
                <a href="${fn:escapeXml(baseUrl)}${separator}page=${page + 1}&amp;pageSize=${effectiveSize}"
                   class="rounded-lg border border-line bg-card px-3.5 py-2 text-sm font-medium text-ink hover:bg-raised">
                    <fmt:message key="ui.pagination.next" />
                </a>
            </c:when>
            <c:otherwise>
                <span aria-disabled="true"
                      class="rounded-lg border border-line bg-raised px-3.5 py-2 text-sm font-medium text-ink-muted">
                    <fmt:message key="ui.pagination.next" />
                </span>
            </c:otherwise>
        </c:choose>
    </div>
</nav>
