document.addEventListener("DOMContentLoaded", () => {
  const menuBtn = document.querySelector("[data-mobile-menu-toggle]");
  const menuPanel = document.querySelector("[data-mobile-menu-panel]");
  if (menuBtn && menuPanel) {
    menuBtn.addEventListener("click", () => {
      const expanded = menuBtn.getAttribute("aria-expanded") === "true";
      menuBtn.setAttribute("aria-expanded", String(!expanded));
      menuPanel.classList.toggle("hidden", expanded);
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

    document.querySelectorAll("form[data-confirm]").forEach((form) => {
      form.addEventListener("submit", (event) => {
        if (form.dataset.confirmed === "true") {
          return;
        }
        event.preventDefault();
        pendingForm = form;
        if (msgEl) {
          msgEl.textContent = form.dataset.confirm || "";
        }
        modal.showModal();
      });
    });

    if (proceedBtn) {
      proceedBtn.addEventListener("click", () => {
        if (pendingForm) {
          pendingForm.dataset.confirmed = "true";
          pendingForm.submit();
        }
        modal.close();
      });
    }

    if (cancelBtn) {
      cancelBtn.addEventListener("click", () => {
        pendingForm = null;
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
});
