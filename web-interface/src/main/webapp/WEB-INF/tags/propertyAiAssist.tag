<%@ tag description="Panneau Assistant IA pour estimation de loyer et description bilingue" pageEncoding="UTF-8" %>
<%@ attribute name="endpoint" required="true" type="java.lang.String" %>
<%@ attribute name="rentInputId" required="true" type="java.lang.String" %>
<%@ attribute name="propertyType" required="false" type="java.lang.String" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<c:set var="activeLocale" value="${not empty sessionScope['immogest.locale'] ? sessionScope['immogest.locale'] : 'fr'}" />
<fmt:setLocale value="${activeLocale}" />
<fmt:setBundle basename="i18n.messages" />

<fmt:message key="property.ai.loading" var="msgLoading" />
<fmt:message key="property.ai.source_openai" var="msgSourceOpenAi" />
<fmt:message key="property.ai.source_nvidia" var="msgSourceNvidia" />
<fmt:message key="property.ai.source_fallback" var="msgSourceFallback" />
<fmt:message key="property.ai.error" var="msgError" />
<fmt:message key="property.ai.copied" var="msgCopied" />

<div class="rounded-xl border border-line bg-raised p-4 space-y-4"
     data-ai-assist-panel="true"
     data-ai-endpoint="${fn:escapeXml(endpoint)}"
     data-ai-rent-input="${fn:escapeXml(rentInputId)}"
     data-ai-default-type="${fn:escapeXml(propertyType)}"
     data-ai-msg-loading="${fn:escapeXml(msgLoading)}"
     data-ai-msg-openai="${fn:escapeXml(msgSourceOpenAi)}"
     data-ai-msg-nvidia="${fn:escapeXml(msgSourceNvidia)}"
     data-ai-msg-fallback="${fn:escapeXml(msgSourceFallback)}"
     data-ai-msg-error="${fn:escapeXml(msgError)}"
     data-ai-msg-copied="${fn:escapeXml(msgCopied)}">
    <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
            <h3 class="text-sm font-medium text-ink"><fmt:message key="property.ai.heading" /></h3>
            <p class="text-xs text-ink-secondary mt-0.5"><fmt:message key="property.ai.subtitle" /></p>
        </div>
        <button type="button" data-ai-generate-btn="true" class="ig-btn-secondary shrink-0">
            <fmt:message key="property.ai.generate" />
        </button>
    </div>

    <p data-ai-error="true" role="alert" class="hidden text-xs font-medium text-rose-700"></p>

    <div data-ai-result="true" class="hidden space-y-3 border-t border-line pt-3">
        <div class="flex flex-wrap items-center justify-between gap-2">
            <div class="flex flex-wrap items-baseline gap-2">
                <span class="text-xs font-medium text-ink-secondary"><fmt:message key="property.ai.rent_label" /> :</span>
                <span data-ai-rent-value="true" class="text-base font-semibold text-ink"></span>
                <span data-ai-rent-range="true" class="text-xs text-ink-secondary"></span>
            </div>
            <div class="flex items-center gap-2">
                <span data-ai-source-badge="true" class="rounded-full bg-card border border-line px-2.5 py-0.5 text-xs text-ink-secondary"></span>
                <button type="button" data-ai-apply-rent="true" class="ig-btn-secondary text-xs py-1 px-2.5">
                    <fmt:message key="property.ai.apply_rent" />
                </button>
            </div>
        </div>
        <p data-ai-rationale="true" class="text-xs text-ink-secondary"></p>

        <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div class="space-y-1">
                <div class="flex items-center justify-between">
                    <label for="ai-desc-fr" class="text-xs font-medium text-ink"><fmt:message key="property.ai.desc_fr" /></label>
                    <button type="button" data-ai-copy-target="ai-desc-fr" class="text-xs text-accent hover:underline">
                        <fmt:message key="property.ai.copy" />
                    </button>
                </div>
                <textarea id="ai-desc-fr" rows="3" readonly="readonly"
                          class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-xs text-ink"></textarea>
            </div>
            <div class="space-y-1">
                <div class="flex items-center justify-between">
                    <label for="ai-desc-en" class="text-xs font-medium text-ink"><fmt:message key="property.ai.desc_en" /></label>
                    <button type="button" data-ai-copy-target="ai-desc-en" class="text-xs text-accent hover:underline">
                        <fmt:message key="property.ai.copy" />
                    </button>
                </div>
                <textarea id="ai-desc-en" rows="3" readonly="readonly"
                          class="block w-full rounded-lg border border-line bg-card px-3 py-2 text-xs text-ink"></textarea>
            </div>
        </div>
    </div>
</div>
