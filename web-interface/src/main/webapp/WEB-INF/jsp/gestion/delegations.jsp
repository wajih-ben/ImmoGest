<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="ctx" value="${pageContext.request.contextPath}" />
<c:set var="delegationAction" value="${ctx}${not empty requestScope['jakarta.servlet.forward.servlet_path'] ? requestScope['jakarta.servlet.forward.servlet_path'] : '/gestion/delegations'}" />

<ui:layout title="Délégations de portefeuille (F-35)" page="gestion">
    <section class="space-y-6">
        <div>
            <h1 class="text-2xl font-medium tracking-tight text-ink">
                Délégations temporaires de portefeuille
            </h1>
            <p class="mt-1 text-sm text-ink-secondary">
                Déléguez temporairement votre portefeuille à un autre gestionnaire actif (1 à 30 jours maximum).
            </p>
        </div>

        <form method="post" action="${delegationAction}"
              class="rounded-xl border border-border bg-surface p-5 space-y-4">
            <input type="hidden" name="_csrf" value="${csrfToken}" />
            <input type="hidden" name="action" value="create" />

            <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div>
                    <label for="sourceId" class="block text-sm font-medium text-ink">Gestionnaire source</label>
                    <select id="sourceId" name="sourceId" required class="mt-1 w-full rounded-lg border border-border px-3 py-2 text-sm">
                        <c:forEach var="mgr" items="${managers}">
                            <option value="${mgr.id}">
                                <c:choose>
                                    <c:when test="${not empty mgr.prenom or not empty mgr.nom}">
                                        <c:out value="${mgr.prenom} ${mgr.nom}" />
                                    </c:when>
                                    <c:otherwise>
                                        <c:out value="${mgr.email}" />
                                    </c:otherwise>
                                </c:choose>
                                (<c:out value="${mgr.email}" />)
                            </option>
                        </c:forEach>
                    </select>
                </div>

                <div>
                    <label for="targetId" class="block text-sm font-medium text-ink">Gestionnaire cible</label>
                    <select id="targetId" name="targetId" required class="mt-1 w-full rounded-lg border border-border px-3 py-2 text-sm">
                        <c:forEach var="mgr" items="${managers}">
                            <option value="${mgr.id}">
                                <c:choose>
                                    <c:when test="${not empty mgr.prenom or not empty mgr.nom}">
                                        <c:out value="${mgr.prenom} ${mgr.nom}" />
                                    </c:when>
                                    <c:otherwise>
                                        <c:out value="${mgr.email}" />
                                    </c:otherwise>
                                </c:choose>
                                (<c:out value="${mgr.email}" />)
                            </option>
                        </c:forEach>
                    </select>
                </div>

                <div>
                    <label for="dateDebut" class="block text-sm font-medium text-ink">Date de début</label>
                    <input id="dateDebut" name="dateDebut" type="date" required
                           class="mt-1 w-full rounded-lg border border-border px-3 py-2 text-sm" />
                </div>

                <div>
                    <label for="dateFin" class="block text-sm font-medium text-ink">Date de fin (max 30 jours)</label>
                    <input id="dateFin" name="dateFin" type="date" required
                           class="mt-1 w-full rounded-lg border border-border px-3 py-2 text-sm" />
                </div>
            </div>

            <div>
                <label for="motif" class="block text-sm font-medium text-ink">Motif (optionnel)</label>
                <input id="motif" name="motif" type="text" maxlength="255"
                       placeholder="Congés, remplacement temporaire..."
                       class="mt-1 w-full rounded-lg border border-border px-3 py-2 text-sm" />
            </div>

            <div>
                <button type="submit"
                        class="inline-flex items-center rounded-lg bg-accent px-4 py-2 text-sm font-medium text-white hover:opacity-90">
                    Créer la délégation
                </button>
            </div>
        </form>

        <div class="rounded-xl border border-border bg-surface overflow-hidden">
            <table class="min-w-full divide-y divide-border text-sm">
                <thead class="bg-surface-muted text-left text-xs uppercase text-ink-secondary">
                    <tr>
                        <th class="px-4 py-3">Source</th>
                        <th class="px-4 py-3">Cible</th>
                        <th class="px-4 py-3">Période</th>
                        <th class="px-4 py-3">Motif</th>
                        <th class="px-4 py-3">Statut</th>
                        <th class="px-4 py-3 text-right">Action</th>
                    </tr>
                </thead>
                <tbody class="divide-y divide-border">
                    <c:forEach var="d" items="${delegations}">
                        <tr>
                            <td class="px-4 py-3"><c:out value="${d.gestionnaireSourceNom()}" /></td>
                            <td class="px-4 py-3"><c:out value="${d.gestionnaireCibleNom()}" /></td>
                            <td class="px-4 py-3"><c:out value="${d.dateDebut()}" /> → <c:out value="${d.dateFin()}" /></td>
                            <td class="px-4 py-3"><c:out value="${empty d.motif() ? '-' : d.motif()}" /></td>
                            <td class="px-4 py-3">
                                <span class="inline-flex rounded-full px-2 py-0.5 text-xs font-medium ${d.active() ? 'bg-emerald-100 text-emerald-800' : 'bg-zinc-100 text-zinc-700'}">
                                    ${d.active() ? 'ACTIVE' : 'RÉVOQUÉE'}
                                </span>
                            </td>
                            <td class="px-4 py-3 text-right">
                                <c:if test="${d.active()}">
                                    <form method="post" action="${delegationAction}" class="inline">
                                        <input type="hidden" name="_csrf" value="${csrfToken}" />
                                        <input type="hidden" name="action" value="revoke" />
                                        <input type="hidden" name="delegationId" value="${d.id()}" />
                                        <button type="submit" class="text-xs font-medium text-red-600 hover:underline">
                                            Révoquer
                                        </button>
                                    </form>
                                </c:if>
                            </td>
                        </tr>
                    </c:forEach>
                    <c:if test="${empty delegations}">
                        <tr>
                            <td colspan="6" class="px-4 py-6 text-center text-ink-secondary">
                                Aucune délégation enregistrée.
                            </td>
                        </tr>
                    </c:if>
                </tbody>
            </table>
        </div>
    </section>
</ui:layout>
