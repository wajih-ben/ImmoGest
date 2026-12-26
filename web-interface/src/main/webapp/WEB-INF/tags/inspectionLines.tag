<%@ tag description="Table dynamique des lignes piece/element/etat d'un etat des lieux (F-13)" pageEncoding="UTF-8" %>
<%@ attribute name="lines" required="true" type="java.util.List" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<div data-inspection-lines-container class="space-y-3">
    <div class="flex items-center justify-between">
        <h3 class="text-sm font-bold text-slate-900"><fmt:message key="inspection.lines.heading" /></h3>
        <button type="button" data-add-inspection-line
                class="rounded-lg border border-indigo-300 bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-800 hover:bg-indigo-100">
            + <fmt:message key="inspection.lines.add" />
        </button>
    </div>

    <div class="overflow-x-auto rounded-xl border border-slate-200">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-600">
            <tr>
                <th scope="col" class="px-3 py-2.5"><fmt:message key="inspection.line.piece" /></th>
                <th scope="col" class="px-3 py-2.5"><fmt:message key="inspection.line.element" /></th>
                <th scope="col" class="px-3 py-2.5"><fmt:message key="inspection.line.etat" /></th>
                <th scope="col" class="px-3 py-2.5"><fmt:message key="inspection.line.comment" /></th>
                <th scope="col" class="px-3 py-2.5 text-right"><fmt:message key="owner.list.col.actions" /></th>
            </tr>
            </thead>
            <tbody data-inspection-lines-body class="divide-y divide-slate-100 bg-white">
            <c:forEach var="line" items="${lines}">
                <tr data-inspection-row>
                    <td class="p-2">
                        <input type="text" name="piece" maxlength="100" required="required"
                               value="${fn:escapeXml(line.piece())}"
                               aria-label="Piece"
                               class="w-full rounded-lg border border-slate-300 px-2.5 py-1.5 text-sm focus:border-indigo-600" />
                    </td>
                    <td class="p-2">
                        <input type="text" name="element" maxlength="100" required="required"
                               value="${fn:escapeXml(line.element())}"
                               aria-label="Element"
                               class="w-full rounded-lg border border-slate-300 px-2.5 py-1.5 text-sm focus:border-indigo-600" />
                    </td>
                    <td class="p-2">
                        <select name="etat" aria-label="Etat"
                                class="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-sm focus:border-indigo-600">
                            <option value="NEUF" <c:if test="${line.etat() == 'NEUF'}">selected="selected"</c:if>>NEUF</option>
                            <option value="BON" <c:if test="${empty line.etat() || line.etat() == 'BON'}">selected="selected"</c:if>>BON</option>
                            <option value="USAGE" <c:if test="${line.etat() == 'USAGE'}">selected="selected"</c:if>>USAGE</option>
                            <option value="DEGRADE" <c:if test="${line.etat() == 'DEGRADE'}">selected="selected"</c:if>>DEGRADE</option>
                        </select>
                    </td>
                    <td class="p-2">
                        <input type="text" name="commentaire"
                               value="${fn:escapeXml(line.commentaire())}"
                               aria-label="Commentaire"
                               class="w-full rounded-lg border border-slate-300 px-2.5 py-1.5 text-sm focus:border-indigo-600" />
                    </td>
                    <td class="p-2 text-right">
                        <button type="button" data-remove-inspection-line
                                class="rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-40">
                            <fmt:message key="inspection.lines.remove" />
                        </button>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>

    <template data-inspection-line-template>
        <tr data-inspection-row>
            <td class="p-2">
                <input type="text" name="piece" maxlength="100" required="required" aria-label="Piece"
                       class="w-full rounded-lg border border-slate-300 px-2.5 py-1.5 text-sm focus:border-indigo-600" />
            </td>
            <td class="p-2">
                <input type="text" name="element" maxlength="100" required="required" aria-label="Element"
                       class="w-full rounded-lg border border-slate-300 px-2.5 py-1.5 text-sm focus:border-indigo-600" />
            </td>
            <td class="p-2">
                <select name="etat" aria-label="Etat"
                        class="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-sm focus:border-indigo-600">
                    <option value="NEUF">NEUF</option>
                    <option value="BON" selected="selected">BON</option>
                    <option value="USAGE">USAGE</option>
                    <option value="DEGRADE">DEGRADE</option>
                </select>
            </td>
            <td class="p-2">
                <input type="text" name="commentaire" aria-label="Commentaire"
                       class="w-full rounded-lg border border-slate-300 px-2.5 py-1.5 text-sm focus:border-indigo-600" />
            </td>
            <td class="p-2 text-right">
                <button type="button" data-remove-inspection-line
                        class="rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-100">
                    <fmt:message key="inspection.lines.remove" />
                </button>
            </td>
        </tr>
    </template>
</div>
