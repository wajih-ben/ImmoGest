<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="doc.page.title" var="pageTitle" />
<fmt:message key="doc.field.expiration" var="lblExpiration" />
<fmt:message key="doc.empty.title" var="emptyTitle" />
<fmt:message key="doc.empty.desc" var="emptyDesc" />

<c:if test="${not empty fieldErrors['dateExpiration']}"><fmt:message key="${fieldErrors['dateExpiration']}" var="errExpiration" /></c:if>

<ui:layout title="${pageTitle} #${bienId}">
    <section class="space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
                <h1 class="text-2xl font-extrabold tracking-tight text-slate-900">
                    <fmt:message key="doc.page.title" /> <c:if test="${bienId != null}">#<c:out value="${bienId}" /></c:if>
                </h1>
                <p class="mt-1 text-sm text-slate-600"><fmt:message key="doc.page.subtitle" /></p>
            </div>
            <c:if test="${bienId != null}">
                <a href="${ctx}/gestion/biens/${bienId}"
                   class="inline-flex items-center self-start rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100">
                    <fmt:message key="property.detail.title" />
                </a>
            </c:if>
        </div>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="form.error.banner" />
                <c:if test="${not empty formErrorDetail}">
                    <p class="mt-1 font-normal"><c:out value="${formErrorDetail}" /></p>
                </c:if>
            </div>
        </c:if>

        <c:if test="${bienId != null}">
            <form method="post" action="${ctx}/gestion/documents" enctype="multipart/form-data"
                  class="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-5">
                <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                <input type="hidden" name="bienId" value="${fn:escapeXml(bienId)}" />

                <h2 class="text-base font-bold text-slate-900"><fmt:message key="doc.upload.heading" /></h2>

                <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
                    <div class="space-y-1.5">
                        <label for="doc-category" class="block text-sm font-semibold text-slate-800">
                            <fmt:message key="doc.field.category" />
                        </label>
                        <select id="doc-category" name="categorie" data-doc-category-select
                                class="block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 shadow-xs focus:border-indigo-600">
                            <option value="PHOTO" <c:if test="${empty formValues['categorie'] || formValues['categorie'] == 'PHOTO'}">selected="selected"</c:if>>PHOTO</option>
                            <option value="DIAGNOSTIC" <c:if test="${formValues['categorie'] == 'DIAGNOSTIC'}">selected="selected"</c:if>>DIAGNOSTIC</option>
                            <option value="BAIL_SIGNE" <c:if test="${formValues['categorie'] == 'BAIL_SIGNE'}">selected="selected"</c:if>>BAIL_SIGNE</option>
                        </select>
                        <c:if test="${not empty fieldErrors['categorie']}">
                            <p role="alert" class="text-xs font-medium text-rose-700"><fmt:message key="${fieldErrors['categorie']}" /></p>
                        </c:if>
                    </div>

                    <div data-doc-expiration-wrapper>
                        <ui:field id="doc-expiration" name="dateExpiration" label="${lblExpiration}" type="date"
                                  value="${formValues['dateExpiration']}" error="${errExpiration}" />
                    </div>

                    <div class="space-y-1.5">
                        <label for="doc-file" class="block text-sm font-semibold text-slate-800">
                            <fmt:message key="doc.field.file" /> <span class="text-rose-600" aria-hidden="true">*</span>
                        </label>
                        <input id="doc-file" name="fichier" type="file" required="required"
                               accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                               class="block w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-700 file:mr-3 file:rounded-md file:border-0 file:bg-indigo-50 file:px-3 file:py-1.5 file:text-xs file:font-semibold file:text-indigo-800" />
                        <c:if test="${not empty fieldErrors['fichier']}">
                            <p role="alert" class="text-xs font-medium text-rose-700"><fmt:message key="${fieldErrors['fichier']}" /></p>
                        </c:if>
                    </div>
                </div>

                <button type="submit"
                        class="inline-flex items-center rounded-lg bg-indigo-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-800">
                    <fmt:message key="doc.upload.submit" />
                </button>
            </form>
        </c:if>

        <c:choose>
            <c:when test="${empty documents}">
                <ui:emptyState title="${emptyTitle}" description="${emptyDesc}" />
            </c:when>
            <c:otherwise>
                <div class="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-xs">
                    <table class="min-w-full divide-y divide-slate-200 text-left text-sm">
                        <thead class="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-600">
                        <tr>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="doc.list.col.name" /></th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="doc.list.col.category" /></th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="doc.list.col.mime" /></th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="doc.list.col.size" /></th>
                            <th scope="col" class="px-4 py-3.5"><fmt:message key="doc.list.col.expiration" /></th>
                            <th scope="col" class="px-4 py-3.5 text-right"><fmt:message key="owner.list.col.actions" /></th>
                        </tr>
                        </thead>
                        <tbody class="divide-y divide-slate-100 bg-white">
                        <c:forEach var="doc" items="${documents}">
                            <tr>
                                <td class="px-4 py-3.5 font-semibold text-slate-900"><c:out value="${doc.nomOriginal()}" /></td>
                                <td class="px-4 py-3.5"><ui:badge status="${doc.categorie()}" /></td>
                                <td class="px-4 py-3.5 font-mono text-xs text-slate-600"><c:out value="${doc.typeMime()}" /></td>
                                <td class="px-4 py-3.5 text-slate-700"><c:out value="${doc.tailleOctets()}" /></td>
                                <td class="px-4 py-3.5 text-slate-700"><c:out value="${not empty doc.dateExpiration() ? doc.dateExpiration() : '-'}" /></td>
                                <td class="px-4 py-3.5 text-right">
                                    <a href="${ctx}/gestion/documents/${doc.id()}/telechargement"
                                       class="inline-flex items-center rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                                        <fmt:message key="doc.list.download" />
                                    </a>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</ui:layout>
