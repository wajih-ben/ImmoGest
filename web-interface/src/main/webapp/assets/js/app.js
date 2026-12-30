document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll('.ig-desktop-nav a, [data-mobile-menu-panel] nav > a').forEach((link) => {
    if (new URL(link.href).pathname === window.location.pathname || (new URL(link.href).pathname.endsWith('/admin/utilisateurs') && window.location.pathname.includes('/admin/'))) link.setAttribute('aria-current', 'page');
  });
  document.querySelectorAll('[data-search-page-size]').forEach((select) => {
    select.addEventListener('change', () => { if (select.form) select.form.requestSubmit(); });
  });
  const beginNavigation = () => {
    document.body.classList.add('is-navigating');
    document.querySelector('main')?.setAttribute('aria-busy', 'true');
  };
  window.addEventListener('pageshow', () => {
    document.body.classList.remove('is-navigating');
    document.querySelector('main')?.removeAttribute('aria-busy');
    document.querySelectorAll('form[data-confirmed]').forEach(form => delete form.dataset.confirmed);
  });
  document.addEventListener('click', event => {
    const link = event.target.closest('a[href]');
    if (!link || event.defaultPrevented || event.button !== 0 || event.ctrlKey || event.metaKey
        || event.shiftKey || event.altKey || link.hasAttribute('download') || link.target === '_blank') return;
    const url = new URL(link.href);
    if (url.origin === location.origin && (url.pathname !== location.pathname || url.search !== location.search)) beginNavigation();
  });
  document.addEventListener('submit', event => {
    if (!event.defaultPrevented && !(event.target.getAttribute('action') || '').includes('/export')
        && event.target.target !== '_blank') beginNavigation();
  });
  const metrics = document.querySelector('[data-dashboard-metrics]');
  if (metrics) {
    const status = metrics.querySelector('[data-metrics-status]');
    const initialStatus = status.textContent;
    const retry = metrics.querySelector('[data-metrics-retry]');
    const loadMetrics = async () => {
      metrics.setAttribute('aria-busy', 'true');
      retry.hidden = true;
      status.textContent = initialStatus;
      try {
        const response = await fetch(metrics.dataset.metricsUrl, {
          credentials: 'same-origin', headers: { 'Accept': 'text/html', 'X-Requested-With': 'XMLHttpRequest' },
          signal: AbortSignal.timeout(6000)
        });
        if (!response.ok || response.redirected) throw new Error('metrics unavailable');
        const markup = await response.text();
        const content = new DOMParser().parseFromString(markup, 'text/html');
        const section = content.getElementById('e3-metrics-heading')?.closest('section');
        if (!section) throw new Error('invalid metrics');
        metrics.replaceChildren(document.importNode(section, true));
      } catch (_error) {
        status.textContent = document.documentElement.lang === 'en' ? 'Indicators unavailable for now.' : 'Indicateurs indisponibles pour le moment.';
        retry.hidden = false;
      } finally { metrics.setAttribute('aria-busy', 'false'); }
    };
    retry.addEventListener('click', loadMetrics);
    loadMetrics();
  }
  const menuBtn = document.querySelector("[data-mobile-menu-toggle]");
  const menuPanel = document.querySelector("[data-mobile-menu-panel]");
  if (menuBtn && menuPanel) {
    menuBtn.addEventListener("click", () => {
      const expanded = menuBtn.getAttribute("aria-expanded") === "true";
      menuBtn.setAttribute("aria-expanded", String(!expanded));
      menuPanel.classList.toggle("hidden", expanded);
    });
    document.addEventListener('keydown', (event) => {
      if (event.key === 'Escape' && menuBtn.getAttribute('aria-expanded') === 'true') {
        menuBtn.setAttribute('aria-expanded', 'false'); menuPanel.classList.add('hidden'); menuBtn.focus();
      }
    });
  }

  document.querySelectorAll("[data-dismiss-flash]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const container = btn.closest("[data-flash-banner]");
      if (container) {
        container.remove();
      }
    });
  });

  const modal = document.querySelector("[data-confirm-dialog]");
  if (modal) {
    const msgEl = modal.querySelector("[data-confirm-message]");
    const proceedBtn = modal.querySelector("[data-confirm-proceed]");
    const cancelBtn = modal.querySelector("[data-confirm-cancel]");
    let pendingForm = null;
    let pendingSubmitter = null;

    document.querySelectorAll("form[data-confirm], form:has([data-confirm])").forEach((form) => {
      form.addEventListener("submit", (event) => {
        if (form.dataset.confirmed === "true") {
          return;
        }
        event.preventDefault();
        pendingForm = form;
        pendingSubmitter = event.submitter;
        if (msgEl) {
          msgEl.textContent = (pendingSubmitter && pendingSubmitter.dataset.confirm) || form.dataset.confirm || "";
        }
        modal.showModal();
      });
    });

    if (proceedBtn) {
      proceedBtn.addEventListener("click", () => {
        if (pendingForm) {
          pendingForm.dataset.confirmed = "true";
          pendingForm.requestSubmit(pendingSubmitter || undefined);
        }
        modal.close();
      });
    }

    modal.addEventListener("close", () => {
      if (pendingSubmitter) pendingSubmitter.focus();
      pendingForm = null;
      pendingSubmitter = null;
    });
    if (cancelBtn) {
      cancelBtn.addEventListener("click", () => {
        pendingForm = null;
        pendingSubmitter = null;
        modal.close();
      });
    }
  }

  document.querySelectorAll("[data-property-subtype-select]").forEach((select) => {
    const form = select.closest("form") || document;
    const syncSubtypeSections = () => {
      const selected = (select.value || "").toUpperCase();
      form.querySelectorAll("[data-subtype-section]").forEach((section) => {
        const match = section.dataset.subtypeSection === selected;
        section.classList.toggle("hidden", !match);
        section.querySelectorAll("input, select, textarea").forEach((input) => {
          input.disabled = !match;
        });
      });
    };
    select.addEventListener("change", syncSubtypeSections);
    syncSubtypeSections();
  });

  document.querySelectorAll("[data-guarantor-toggle]").forEach((checkbox) => {
    const form = checkbox.closest("form") || document;
    const panel = form.querySelector("[data-guarantor-fields]");
    if (!panel) {
      return;
    }
    const syncGuarantor = () => {
      const enabled = checkbox.checked;
      panel.classList.toggle("hidden", !enabled);
      panel.querySelectorAll("input").forEach((input) => {
        input.disabled = !enabled;
      });
    };
    checkbox.addEventListener("change", syncGuarantor);
    syncGuarantor();
  });

  document.querySelectorAll("[data-doc-category-select]").forEach((select) => {
    const form = select.closest("form") || document;
    const expWrapper = form.querySelector("[data-doc-expiration-wrapper]");
    const expInput = expWrapper ? expWrapper.querySelector("input") : null;
    if (!expWrapper || !expInput) {
      return;
    }
    const syncExp = () => {
      const isDiag = select.value === "DIAGNOSTIC";
      expWrapper.classList.toggle("hidden", !isDiag);
      expInput.disabled = !isDiag;
      expInput.required = isDiag;
      if (!isDiag) {
        expInput.value = "";
      }
    };
    select.addEventListener("change", syncExp);
    syncExp();
  });

  document.querySelectorAll("[data-inspection-lines-container]").forEach((container) => {
    const tbody = container.querySelector("[data-inspection-lines-body]");
    const addBtn = container.querySelector("[data-add-inspection-line]");
    const template = container.querySelector("template[data-inspection-line-template]");
    if (!tbody || !addBtn || !template) {
      return;
    }

    const updateRemoveButtons = () => {
      const rows = tbody.querySelectorAll("tr[data-inspection-row]");
      rows.forEach((row) => {
        const removeBtn = row.querySelector("[data-remove-inspection-line]");
        if (removeBtn) {
          removeBtn.disabled = rows.length <= 1;
        }
      });
    };

    addBtn.addEventListener("click", () => {
      const clone = template.content.cloneNode(true);
      tbody.appendChild(clone);
      updateRemoveButtons();
    });

    tbody.addEventListener("click", (event) => {
      const btn = event.target.closest("[data-remove-inspection-line]");
      if (!btn) {
        return;
      }
      const rows = tbody.querySelectorAll("tr[data-inspection-row]");
      if (rows.length <= 1) {
        return;
      }
      const row = btn.closest("tr[data-inspection-row]");
      if (row) {
        row.remove();
        updateRemoveButtons();
      }
    });

    updateRemoveButtons();
  });

  document.querySelectorAll("[data-ai-assist-panel]").forEach((panel) => {
    const form = panel.closest("form");
    const generateBtn = panel.querySelector("[data-ai-generate-btn]");
    const resultBox = panel.querySelector("[data-ai-result]");
    const errorEl = panel.querySelector("[data-ai-error]");
    const rentValueEl = panel.querySelector("[data-ai-rent-value]");
    const rentRangeEl = panel.querySelector("[data-ai-rent-range]");
    const sourceBadgeEl = panel.querySelector("[data-ai-source-badge]");
    const rationaleEl = panel.querySelector("[data-ai-rationale]");
    const applyBtn = panel.querySelector("[data-ai-apply-rent]");
    const descFrEl = panel.querySelector("#ai-desc-fr");
    const descEnEl = panel.querySelector("#ai-desc-en");
    if (!form || !generateBtn) {
      return;
    }

    const originalLabel = generateBtn.textContent;
    let lastEstimatedRent = "";

    const fieldVal = (name) => {
      const el = form.querySelector(`[name="${name}"]`);
      if (!el || el.disabled) return "";
      if (el.type === "checkbox") return el.checked ? "true" : "false";
      return (el.value || "").trim();
    };

    generateBtn.addEventListener("click", async () => {
      errorEl.classList.add("hidden");
      errorEl.textContent = "";
      generateBtn.disabled = true;
      generateBtn.textContent = panel.dataset.aiMsgLoading || "...";

      const params = new URLSearchParams();
      const csrfToken = fieldVal("_csrf");
      if (csrfToken) params.set("_csrf", csrfToken);
      const typeVal = fieldVal("type") || panel.dataset.aiDefaultType || "APPARTEMENT";
      params.set("type", typeVal);
      ["ville", "quartier", "rue", "surface", "nbPieces", "charges", "etage",
       "ascenseur", "balcon", "surfaceJardin", "garage", "activiteAutorisee", "vitrine"]
        .forEach((name) => {
          const val = fieldVal(name);
          if (val !== "") params.set(name, val);
        });

      try {
        const res = await fetch(panel.dataset.aiEndpoint, {
          method: "POST",
          credentials: "same-origin",
          headers: {
            "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
            "Accept": "application/json",
            "X-CSRF-Token": csrfToken
          },
          body: params.toString()
        });
        if (!res.ok) {
          throw new Error("HTTP " + res.status);
        }
        const data = await res.json();
        lastEstimatedRent = data.estimatedRentMad != null ? String(data.estimatedRentMad) : "";
        rentValueEl.textContent = lastEstimatedRent ? `${lastEstimatedRent} MAD` : "-";
        rentRangeEl.textContent = (data.rentMinMad != null && data.rentMaxMad != null)
          ? `(${data.rentMinMad} – ${data.rentMaxMad} MAD)` : "";
        sourceBadgeEl.textContent = data.source === "openai"
          ? (panel.dataset.aiMsgOpenai || "OpenAI")
          : data.source === "nvidia"
            ? (panel.dataset.aiMsgNvidia || "NVIDIA AI")
            : (panel.dataset.aiMsgFallback || "Local");
        rationaleEl.textContent = data.rationale || "";
        if (descFrEl) descFrEl.value = data.descriptionFr || "";
        if (descEnEl) descEnEl.value = data.descriptionEn || "";
        resultBox.classList.remove("hidden");
      } catch (_err) {
        errorEl.textContent = panel.dataset.aiMsgError || "Error";
        errorEl.classList.remove("hidden");
      } finally {
        generateBtn.disabled = false;
        generateBtn.textContent = originalLabel;
      }
    });

    if (applyBtn) {
      applyBtn.addEventListener("click", () => {
        const target = document.getElementById(panel.dataset.aiRentInput);
        if (target && lastEstimatedRent) {
          target.value = lastEstimatedRent;
          target.focus();
        }
      });
    }

    panel.querySelectorAll("[data-ai-copy-target]").forEach((btn) => {
      const origCopy = btn.textContent;
      btn.addEventListener("click", async () => {
        const target = panel.querySelector("#" + btn.dataset.aiCopyTarget);
        if (!target || !target.value || !navigator.clipboard) return;
        try {
          await navigator.clipboard.writeText(target.value);
          btn.textContent = panel.dataset.aiMsgCopied || "Copied";
          setTimeout(() => { btn.textContent = origCopy; }, 1500);
        } catch (_ignored) {}
      });
    });
  });
});
