<%@ tag description="Etat vide ou erreur reutilisable" pageEncoding="UTF-8" %>
<%@ attribute name="title" required="true" type="java.lang.String" %>
<%@ attribute name="description" required="false" type="java.lang.String" %>
<%@ attribute name="variant" required="false" type="java.lang.String" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<c:set var="containerClass" value="${variant == 'error' ? 'border-rose-200 bg-rose-50 text-rose-900' : 'border-line bg-card text-ink'}" />

<div class="rounded-2xl border p-8 text-center ${containerClass}">
    <h3 class="text-base font-medium"><c:out value="${title}" /></h3>
    <c:if test="${not empty description}">
        <p class="mt-1.5 text-sm text-ink-secondary"><c:out value="${description}" /></p>
    </c:if>
    <div class="mt-4">
        <jsp:doBody />
    </div>
</div>
