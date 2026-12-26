(function () {
  function deriveClerkScriptSrc(publishableKey) {
    if (!publishableKey) {
      return null;
    }
    const parts = publishableKey.split("_");
    if (parts.length < 3) {
      return null;
    }
    try {
      const decoded = atob(parts[2]).replace(/\$/g, "").trim();
      if (!decoded || !/^[a-z0-9.-]+$/i.test(decoded)) {
        return null;
      }
      return "https://" + decoded + "/npm/@clerk/clerk-js@5/dist/clerk.browser.js";
    } catch (_err) {
      return null;
    }
  }

  function showLoadError(mount) {
    const msg = mount.dataset.loadError || "Unable to load authentication widget.";
    mount.className = "mt-4 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-900";
    mount.textContent = msg;
  }

  document.addEventListener("DOMContentLoaded", () => {
    const mount = document.getElementById("clerk-sign-in");
    if (!mount) {
      return;
    }
    const publishableKey = mount.dataset.clerkPublishableKey;
    const redirectUrl = mount.dataset.redirectUrl || "/";
    const serverAuthenticated = mount.dataset.serverAuthenticated === "true";
    if (!publishableKey) {
      return;
    }

    const scriptSrc = deriveClerkScriptSrc(publishableKey);
    if (!scriptSrc) {
      showLoadError(mount);
      return;
    }

    const script = document.createElement("script");
    script.async = true;
    script.crossOrigin = "anonymous";
    script.dataset.clerkPublishableKey = publishableKey;
    script.src = scriptSrc;

    script.onerror = () => showLoadError(mount);

    script.onload = async () => {
      try {
        if (!window.Clerk) {
          showLoadError(mount);
          return;
        }
        await window.Clerk.load();

        if (window.Clerk.user) {
          if (serverAuthenticated) {
            window.location.assign(redirectUrl);
            return;
          }
          // Server session is unauthenticated (e.g. after /deconnexion); reset stale client session before rendering SignIn.
          await window.Clerk.signOut();
        }

        mount.innerHTML = "";
        mount.className = "mt-5 w-full";
        window.Clerk.mountSignIn(mount, {
          afterSignInUrl: redirectUrl,
          afterSignUpUrl: redirectUrl,
          appearance: {
            variables: {
              colorPrimary: "#4338ca",
              colorText: "#0f172a",
              colorTextSecondary: "#475569",
              colorBackground: "#ffffff",
              colorInputBackground: "#ffffff",
              colorInputText: "#0f172a",
              colorDanger: "#be123c",
              borderRadius: "0.625rem",
              fontFamily: "ui-sans-serif, system-ui, -apple-system, BlinkMacSystemFont, sans-serif"
            },
            elements: {
              rootBox: { width: "100%", maxWidth: "100%" },
              cardBox: { width: "100%", maxWidth: "100%", boxShadow: "none", border: "1px solid #e2e8f0", borderRadius: "1rem" },
              card: { width: "100%", maxWidth: "100%", boxShadow: "none", border: "none", backgroundColor: "#ffffff" },
              formButtonPrimary: { backgroundColor: "#4338ca", fontWeight: "600", boxShadow: "none" }
            }
          }
        });
      } catch (_err) {
        showLoadError(mount);
      }
    };

    document.head.appendChild(script);
  });
})();
