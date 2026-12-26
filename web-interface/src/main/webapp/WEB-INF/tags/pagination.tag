<%@ tag description="Pagination accessible basee sur index 0" pageEncoding="UTF-8" %>
<%@ attribute name="baseUrl" required="true" type="java.lang.String" %>
<%@ attribute name="page" required="true" type="java.lang.Integer" %>
<%@ attribute name="pageSize" required="true" type="java.lang.Integer" %>
<%@ attribute name="total" required="true" type="java.lang.Long" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<c:set var="effectiveSize" value="${pageSize > 0 ? pageSize : 20}" />
<c:set var="totalPages" value="${total <= 0 ? 1 : ((total + effectiveSize - 1) - ((total + effectiveSize - 1) % effectiveSize)) / effectiveSize}" />
<c:set var="hasPrev" value="${page > 0}" />
<c:set var="hasNext" value="${(page + 1) * effectiveSize < total}" />
<c:set var="separator" value="${fn:contains(baseUrl, '?') ? '&' : '?'}" />

<nav aria-label="Pagination" class="mt-6 flex flex-col sm:flex-row items-center justify-between gap-3 border-t border-slate-200 pt-4">
    <p class="text-sm text-slate-600">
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
                   class="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100">
                    <fmt:message key="ui.pagination.prev" />
                </a>
            </c:when>
            <c:otherwise>
                <span aria-disabled="true"
                      class="rounded-lg border border-slate-200 bg-slate-100 px-3.5 py-2 text-sm font-semibold text-slate-400">
                    <fmt:message key="ui.pagination.prev" />
                </span>
            </c:otherwise>
        </c:choose>

        <c:choose>
            <c:when test="${hasNext}">
                <a href="${fn:escapeXml(baseUrl)}${separator}page=${page + 1}&amp;pageSize=${effectiveSize}"
                   class="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100">
                    <fmt:message key="ui.pagination.next" />
                </a>
            </c:when>
            <c:otherwise>
                <span aria-disabled="true"
                      class="rounded-lg border border-slate-200 bg-slate-100 px-3.5 py-2 text-sm font-semibold text-slate-400">
                    <fmt:message key="ui.pagination.next" />
                </span>
            </c:otherwise>
        </c:choose>
    </div>
</nav>
