<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<fmt:message key="admin.page.title" var="pageTitle" />
<fmt:message key="admin.users.empty" var="emptyUsersTitle" />
<fmt:message key="admin.users.new.password" var="lblPassword" />
<fmt:message key="admin.users.new.login" var="lblLogin" />
<fmt:message key="admin.users.new.email" var="lblEmail" />
<fmt:message key="admin.users.new.nom" var="lblNom" />
<fmt:message key="admin.users.new.prenom" var="lblPrenom" />
<fmt:message key="admin.users.new.telephone" var="lblTelephone" />
<fmt:message key="admin.agencies.nom" var="lblAgencyNom" />
<fmt:message key="admin.agencies.ville" var="lblAgencyVille" />
<fmt:message key="admin.agencies.adresse" var="lblAgencyAdresse" />
<fmt:message key="admin.types.code" var="lblTypeCode" />
<fmt:message key="admin.types.libelle" var="lblTypeLibelle" />
<fmt:message key="admin.users.confirm_deactivate" var="confirmDeactivateMsg" />

<c:if test="${not empty fieldErrors['password']}"><fmt:message key="${fieldErrors['password']}" var="errPassword" /></c:if>
<c:if test="${not empty fieldErrors['login']}"><fmt:message key="${fieldErrors['login']}" var="errLogin" /></c:if>
<c:if test="${not empty fieldErrors['email']}"><fmt:message key="${fieldErrors['email']}" var="errEmail" /></c:if>
<c:if test="${not empty fieldErrors['nom']}"><fmt:message key="${fieldErrors['nom']}" var="errNom" /></c:if>
<c:if test="${not empty fieldErrors['prenom']}"><fmt:message key="${fieldErrors['prenom']}" var="errPrenom" /></c:if>
<c:if test="${not empty fieldErrors['telephone']}"><fmt:message key="${fieldErrors['telephone']}" var="errTelephone" /></c:if>
<c:if test="${not empty fieldErrors['agencyNom']}"><fmt:message key="${fieldErrors['agencyNom']}" var="errAgencyNom" /></c:if>
<c:if test="${not empty fieldErrors['agencyVille']}"><fmt:message key="${fieldErrors['agencyVille']}" var="errAgencyVille" /></c:if>
<c:if test="${not empty fieldErrors['agencyAdresse']}"><fmt:message key="${fieldErrors['agencyAdresse']}" var="errAgencyAdresse" /></c:if>
<c:if test="${not empty fieldErrors['agencyEmail']}"><fmt:message key="${fieldErrors['agencyEmail']}" var="errAgencyEmail" /></c:if>
<c:if test="${not empty fieldErrors['typeCode']}"><fmt:message key="${fieldErrors['typeCode']}" var="errTypeCode" /></c:if>
<c:if test="${not empty fieldErrors['typeLibelle']}"><fmt:message key="${fieldErrors['typeLibelle']}" var="errTypeLibelle" /></c:if>

<fmt:message key="admin.users.new.role" var="lblRole" />
<fmt:message key="admin.users.new.agency" var="lblAgency" />
<fmt:message key="admin.users.search" var="lblSearch" />

<ui:layout title="${pageTitle}" page="admin">
    <section class="ig-admin space-y-6">
        <div class="flex flex-col sm:flex-row sm:items-end sm:justify-between gap-3">
            <div>
                <h1 class="text-2xl font-medium tracking-tight text-ink">
                    <fmt:message key="admin.page.title" />
                </h1>
                <p class="mt-1 text-sm text-ink-secondary">
                    <fmt:message key="admin.page.subtitle" />
                </p>
            </div>

        </div>

        <nav class="ig-admin-tabs" aria-label="${pageTitle}">
            <c:forEach var="tab" items="${['users','agencies','types','audit']}">
                <a href="${ctx}/admin/utilisateurs?section=${tab}" aria-current="${adminSection == tab ? 'page' : 'false'}"><fmt:message key="admin.tabs.${tab}" /></a>
            </c:forEach>
        </nav>

        <c:if test="${hasValidationError}">
            <div role="alert" class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-900">
                <fmt:message key="admin.error.banner" />
                <c:if test="${not empty fieldErrors['role']}">
                    <span class="block mt-1 text-xs"><fmt:message key="${fieldErrors['role']}" /></span>
                </c:if>
            </div>
        </c:if>

        <c:if test="${adminSection == 'users'}">
        <section class="ig-card p-5 sm:p-6 space-y-5">
            <h2 class="text-base font-medium text-ink">
                <fmt:message key="admin.users.heading" />
            </h2>

            <form method="get" action="${ctx}/admin/utilisateurs" class="ig-admin-search">
                <input type="hidden" name="section" value="users" />
                <div><label for="admin-q"><fmt:message key="admin.users.search" /></label>
                    <input id="admin-q" name="q" type="search" value="${fn:escapeXml(adminQuery)}" maxlength="150" /></div>
                <div><label for="admin-role-filter"><fmt:message key="admin.users.new.role" /></label>
                    <select id="admin-role-filter" name="filterRole"><option value=""><fmt:message key="admin.users.all_roles" /></option>
                        <c:forEach var="roleItem" items="${allRoles}"><option value="${roleItem}" ${adminRoleFilter == roleItem ? 'selected' : ''}><c:out value="${roleItem}" /></option></c:forEach>
                    </select></div>
                <button type="submit" class="ig-btn-primary-sm"><fmt:message key="admin.users.filter" /></button>
                <a href="${ctx}/admin/utilisateurs"><fmt:message key="biens.filter.reset" /></a>
            </form>
            <c:choose>
                <c:when test="${empty users}">
                    <ui:emptyState title="${emptyUsersTitle}" />
                </c:when>
                <c:otherwise>
                    <div class="overflow-x-auto rounded-xl border border-line">
                        <table class="ig-admin-users-table min-w-full divide-y divide-line text-sm">
                            <thead class="bg-raised text-left text-xs font-medium text-ink-secondary">
                                <tr>
                                    <th class="px-4 py-3"><fmt:message key="admin.users.col.user" /></th>
                                    <th class="px-4 py-3"><fmt:message key="admin.users.col.clerk_id" /></th>
                                    <th class="px-4 py-3"><fmt:message key="admin.users.col.role" /></th>
                                    <th class="px-4 py-3"><fmt:message key="admin.users.col.status" /></th>
                                    <th class="px-4 py-3 text-right"><fmt:message key="admin.users.col.actions" /></th>
                                </tr>
                            </thead>
                            <tbody class="divide-y divide-line bg-card">
                                <c:forEach var="u" items="${users}">
                                    <tr class="hover:bg-raised">
                                        <td class="px-4 py-3">
                                            <div class="font-medium text-ink">
                                                <c:choose>
                                                    <c:when test="${not empty u.prenom() or not empty u.nom()}">
                                                        <c:out value="${u.prenom()}" /> <c:out value="${u.nom()}" />
                                                    </c:when>
                                                    <c:when test="${not empty u.email()}">
                                                        <c:out value="${fn:substringBefore(u.email(), '@')}" />
                                                    </c:when>
                                                    <c:otherwise>
                                                        <c:out value="${u.login()}" />
                                                    </c:otherwise>
                                                </c:choose>
                                            </div>
                                            <div class="text-xs text-ink-muted">
                                                <c:choose>
                                                    <c:when test="${not empty u.login() and not fn:startsWith(u.login(), 'user_') and u.login() != u.email()}">
                                                        <c:out value="${u.login()}" /> &middot; <c:out value="${u.email()}" />
                                                    </c:when>
                                                    <c:otherwise>
                                                        <c:out value="${u.email()}" />
                                                    </c:otherwise>
                                                </c:choose>
                                            </div>
                                        </td>
                                        <td class="px-4 py-3 text-xs font-mono text-ink-secondary" title="${fn:escapeXml(u.clerkId())}">
                                            <c:choose>
                                                <c:when test="${not empty u.clerkId()}">
                                                    <c:out value="${u.clerkId()}" />
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="text-ink-muted"><fmt:message key="admin.users.no_clerk_id" /></span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="px-4 py-3">
                                            <form method="post" action="${ctx}/admin/utilisateurs" class="flex items-center gap-2 whitespace-nowrap">
                                                <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                                                <input type="hidden" name="action" value="update-role" />
                                                <input type="hidden" name="userId" value="${u.id()}" />
                                                <select name="role" aria-label="${lblRole}"
                                                        class="rounded-lg border border-line bg-card px-2.5 py-1.5 text-xs font-medium text-ink">
                                                    <c:forEach var="roleItem" items="${allRoles}">
                                                        <option value="${fn:escapeXml(roleItem)}" <c:if test="${u.role() == roleItem}">selected="selected"</c:if>>
                                                            <c:out value="${roleItem}" />
                                                        </option>
                                                    </c:forEach>
                                                </select>
                                                <select name="agenceId" aria-label="${lblAgency}"
                                                        class="rounded-lg border border-line bg-card px-2.5 py-1.5 text-xs text-ink-secondary">
                                                    <option value=""><fmt:message key="admin.users.no_agency" /></option>
                                                    <c:forEach var="ag" items="${agencies}">
                                                        <option value="${ag.id()}" <c:if test="${u.agenceId() == ag.id()}">selected="selected"</c:if>>
                                                            <c:out value="${ag.nom()}" />
                                                        </option>
                                                    </c:forEach>
                                                </select>
                                                <button type="submit"
                                                        class="ig-btn-primary-sm">
                                                    <fmt:message key="admin.users.save_role" />
                                                </button>
                                            </form>
                                        </td>
                                        <td class="px-4 py-3">
                                            <ui:badge status="${u.actif() ? 'ACTIF' : 'INACTIF'}" />
                                        </td>
                                        <td class="px-4 py-3 text-right">
                                            <form method="post" action="${ctx}/admin/utilisateurs" class="inline">
                                                <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                                                <input type="hidden" name="action" value="toggle-active" />
                                                <input type="hidden" name="userId" value="${u.id()}" />
                                                <input type="hidden" name="actif" value="${u.actif() ? 'false' : 'true'}" />
                                                <c:choose>
                                                    <c:when test="${u.actif()}">
                                                        <button type="submit" data-confirm="${fn:escapeXml(confirmDeactivateMsg)}"
                                                                class="rounded-lg border border-rose-300 bg-rose-50 px-3 py-1.5 text-xs font-medium text-rose-800 hover:bg-rose-100">
                                                            <fmt:message key="admin.users.deactivate" />
                                                        </button>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <button type="submit"
                                                                class="rounded-lg border border-emerald-300 bg-emerald-50 px-3 py-1.5 text-xs font-medium text-emerald-800 hover:bg-emerald-100">
                                                            <fmt:message key="admin.users.activate" />
                                                        </button>
                                                    </c:otherwise>
                                                </c:choose>
                                            </form>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:otherwise>
            </c:choose>

            <ui:pagination baseUrl="${adminPaginationUrl}" page="${adminUserPage}" pageSize="${10}" total="${adminUserTotal}" />
            <details class="ig-admin-create" ${adminOpenCreate ? 'open' : ''}>
                <summary><fmt:message key="admin.users.new.heading" /></summary>
            <form method="post" action="${ctx}/admin/utilisateurs" class="border-t border-line pt-5 space-y-4">
                <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                <input type="hidden" name="action" value="create-user" />
                <h3 class="text-sm font-medium text-ink"><fmt:message key="admin.users.new.heading" /></h3>
                <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                    <ui:field id="new-user-login" name="login" label="${lblLogin}" required="true"
                              value="${formValues['login']}" error="${errLogin}" />
                    <ui:field id="new-user-email" name="email" type="email" label="${lblEmail}" required="true"
                              value="${formValues['email']}" error="${errEmail}" />
                    <ui:field id="new-user-prenom" name="prenom" label="${lblPrenom}" required="true"
                              value="${formValues['prenom']}" error="${errPrenom}" />
                    <ui:field id="new-user-nom" name="nom" label="${lblNom}" required="true"
                              value="${formValues['nom']}" error="${errNom}" />
                    <ui:field id="new-user-password" name="password" type="password" label="${lblPassword}" required="true"
                              value="" error="${errPassword}" />
                    <ui:field id="new-user-tel" name="telephone" label="${lblTelephone}"
                              value="${formValues['telephone']}" error="${errTelephone}" />
                    <div class="space-y-1.5">
                        <label for="new-user-role" class="block text-sm font-medium text-ink">
                            <fmt:message key="admin.users.new.role" />
                        </label>
                        <select id="new-user-role" name="role"
                                class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm text-ink">
                            <c:forEach var="roleItem" items="${allRoles}">
                                <option value="${fn:escapeXml(roleItem)}" <c:if test="${(empty formValues['role'] ? 'LOCATAIRE' : formValues['role']) == roleItem}">selected="selected"</c:if>>
                                    <c:out value="${roleItem}" />
                                </option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="space-y-1.5">
                        <label for="new-user-agency" class="block text-sm font-medium text-ink">
                            <fmt:message key="admin.users.new.agency" />
                        </label>
                        <select id="new-user-agency" name="agenceId"
                                class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-sm text-ink">
                            <option value=""><fmt:message key="admin.users.no_agency" /></option>
                            <c:forEach var="ag" items="${agencies}">
                                <option value="${ag.id()}" ${formValues['agenceId'] == ag.id() ? 'selected' : ''}><c:out value="${ag.nom()}" /></option>
                            </c:forEach>
                        </select>
                    </div>
                </div>
                <div>
                    <button type="submit"
                            class="ig-btn-primary">
                        <fmt:message key="admin.users.new.submit" />
                    </button>
                </div>
            </form>
            </details>
        </section>
        </c:if>

        <div class="ig-admin-reference">
            <c:if test="${adminSection == 'agencies'}">
            <section class="ig-card p-5 sm:p-6 space-y-4">
                <h2 class="text-base font-medium text-ink"><fmt:message key="admin.agencies.heading" /></h2>
                <c:if test="${empty agencies}">
                    <p class="text-sm text-ink-muted"><fmt:message key="admin.agencies.empty" /></p>
                </c:if>
                <c:if test="${not empty agencies}">
                    <ul class="divide-y divide-line rounded-xl border border-line text-sm">
                        <c:forEach var="ag" items="${agencies}">
                            <li class="px-4 py-2.5 flex items-center justify-between">
                                <span class="font-medium text-ink"><c:out value="${ag.nom()}" /></span>
                                <span class="text-xs text-ink-muted"><c:out value="${ag.ville()}" /></span>
                            </li>
                        </c:forEach>
                    </ul>
                </c:if>

                <form method="post" action="${ctx}/admin/agences" class="space-y-3 border-t border-line pt-4">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
                        <ui:field id="ag-nom" name="nom" label="${lblAgencyNom}" required="true"
                                  value="${formValues['agencyNom']}" error="${errAgencyNom}" />
                        <ui:field id="ag-ville" name="ville" label="${lblAgencyVille}" required="true"
                                  value="${formValues['agencyVille']}" error="${errAgencyVille}" />
                    </div>
                    <ui:field id="ag-adresse" name="adresse" label="${lblAgencyAdresse}" required="true"
                              value="${formValues['agencyAdresse']}" error="${errAgencyAdresse}" />
                    <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
                        <ui:field id="ag-tel" name="telephone" label="${lblTelephone}"
                                  value="${formValues['agencyTelephone']}" />
                        <ui:field id="ag-email" name="email" type="email" label="${lblEmail}"
                                  value="${formValues['agencyEmail']}" error="${errAgencyEmail}" />
                    </div>
                    <button type="submit"
                            class="ig-btn-primary-sm">
                        <fmt:message key="admin.agencies.submit" />
                    </button>
                </form>
            </section>

            </c:if>
            <c:if test="${adminSection == 'types'}">
            <section class="ig-card p-5 sm:p-6 space-y-4">
                <h2 class="text-base font-medium text-ink"><fmt:message key="admin.types.heading" /></h2>
                <c:if test="${empty propertyTypes}">
                    <p class="text-sm text-ink-muted"><fmt:message key="admin.types.empty" /></p>
                </c:if>
                <c:if test="${not empty propertyTypes}">
                    <ul class="divide-y divide-line rounded-xl border border-line text-sm">
                        <c:forEach var="pt" items="${propertyTypes}">
                            <li class="px-4 py-2.5 flex items-center justify-between">
                                <span class="font-mono text-xs font-medium text-accent"><c:out value="${pt.code()}" /></span>
                                <span class="text-ink-secondary"><c:out value="${pt.libelle()}" /></span>
                            </li>
                        </c:forEach>
                    </ul>
                </c:if>

                <form method="post" action="${ctx}/admin/types-bien" class="space-y-3 border-t border-line pt-4">
                    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrfToken)}" />
                    <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
                        <ui:field id="type-code" name="code" label="${lblTypeCode}" required="true"
                                  value="${formValues['typeCode']}" error="${errTypeCode}" />
                        <ui:field id="type-libelle" name="libelle" label="${lblTypeLibelle}" required="true"
                                  value="${formValues['typeLibelle']}" error="${errTypeLibelle}" />
                    </div>
                    <button type="submit"
                            class="ig-btn-primary-sm">
                        <fmt:message key="admin.types.submit" />
                    </button>
                </form>
            </section>
            </c:if>
        </div>

        <c:if test="${adminSection == 'audit'}">
        <section class="ig-card p-5 sm:p-6 space-y-4">
            <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
                <div>
                    <h2 class="text-base font-medium text-ink"><fmt:message key="admin.audit.heading" /></h2>
                    <p class="text-xs text-ink-muted"><fmt:message key="admin.audit.subtitle" /></p>
                </div>
                <a href="${ctx}/admin/audit/export${auditExportQuery}" download
                   class="ig-btn-secondary-sm">
                    <fmt:message key="admin.audit.export_csv" />
                </a>
            </div>

            <form method="get" action="${ctx}/admin/utilisateurs" class="flex flex-wrap items-end gap-2">
                <input type="hidden" name="section" value="audit" />
                <label class="text-xs text-ink-muted"><fmt:message key="admin.audit.filter.user" />
                    <input type="text" name="auditUser" value="<c:out value='${auditFilter.utilisateur()}' />" class="ig-input block mt-1" /></label>
                <label class="text-xs text-ink-muted"><fmt:message key="admin.audit.filter.action" />
                    <input type="text" name="auditAction" value="<c:out value='${auditFilter.action()}' />" class="ig-input block mt-1" /></label>
                <label class="text-xs text-ink-muted"><fmt:message key="admin.audit.filter.entity" />
                    <input type="text" name="auditEntite" value="<c:out value='${auditFilter.entite()}' />" class="ig-input block mt-1" /></label>
                <label class="text-xs text-ink-muted"><fmt:message key="admin.audit.filter.from" />
                    <input type="date" name="auditFrom" value="${auditFilter.from()}" class="ig-input block mt-1" /></label>
                <label class="text-xs text-ink-muted"><fmt:message key="admin.audit.filter.to" />
                    <input type="date" name="auditTo" value="${auditFilter.to()}" class="ig-input block mt-1" /></label>
                <button type="submit" class="ig-btn-secondary-sm"><fmt:message key="admin.audit.filter.apply" /></button>
                <a href="${ctx}/admin/utilisateurs?section=audit" class="ig-btn-secondary-sm"><fmt:message key="admin.audit.filter.reset" /></a>
                <span class="text-xs text-ink-muted">${auditTotal} <fmt:message key="admin.audit.total" /></span>
            </form>

            <c:choose>
                <c:when test="${empty auditLogs}">
                    <p class="text-sm text-ink-muted"><fmt:message key="admin.audit.empty" /></p>
                </c:when>
                <c:otherwise>
                    <div class="overflow-x-auto rounded-xl border border-line">
                        <table class="min-w-full divide-y divide-line text-xs">
                            <thead class="bg-raised text-left font-medium text-ink-secondary">
                                <tr>
                                    <th class="px-3 py-2.5"><fmt:message key="admin.audit.col.date" /></th>
                                    <th class="px-3 py-2.5"><fmt:message key="admin.audit.col.actor" /></th>
                                    <th class="px-3 py-2.5"><fmt:message key="admin.audit.col.action" /></th>
                                    <th class="px-3 py-2.5"><fmt:message key="admin.audit.col.entity" /></th>
                                    <th class="px-3 py-2.5"><fmt:message key="admin.audit.col.details" /></th>
                                    <th class="px-3 py-2.5"><fmt:message key="admin.audit.col.ip" /></th>
                                </tr>
                            </thead>
                            <tbody class="divide-y divide-line bg-card">
                                <c:forEach var="entry" items="${auditLogs}">
                                    <tr>
                                        <td class="px-3 py-2 text-ink-muted"><c:out value="${entry.dateAction()}" /></td>
                                        <td class="px-3 py-2 font-medium text-ink"><c:out value="${entry.utilisateurLogin()}" /></td>
                                        <td class="px-3 py-2"><c:out value="${entry.action()}" /></td>
                                        <td class="px-3 py-2">
                                            <c:out value="${entry.entite()}" />
                                            <c:if test="${entry.entiteId() != null}">#<c:out value="${entry.entiteId()}" /></c:if>
                                        </td>
                                        <td class="px-3 py-2 text-ink-secondary"><c:out value="${entry.details()}" /></td>
                                        <td class="px-3 py-2 font-mono text-ink-muted"><c:out value="${entry.adresseIp()}" /></td>
                                    </tr>
                                </c:forEach>
                            </tbody>
                        </table>
                    </div>
                    <div class="flex items-center gap-2 text-xs">
                        <c:if test="${auditPage > 0}">
                            <a class="ig-btn-secondary-sm" href="${ctx}/admin/utilisateurs?section=audit&amp;auditPage=${auditPage - 1}${auditFilterQueryAmp}"><fmt:message key="admin.audit.prev" /></a>
                        </c:if>
                        <span class="text-ink-muted">${auditPage + 1}</span>
                        <c:if test="${(auditPage + 1) * 25 < auditTotal}">
                            <a class="ig-btn-secondary-sm" href="${ctx}/admin/utilisateurs?section=audit&amp;auditPage=${auditPage + 1}${auditFilterQueryAmp}"><fmt:message key="admin.audit.next" /></a>
                        </c:if>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
        </c:if>
    </section>
</ui:layout>
