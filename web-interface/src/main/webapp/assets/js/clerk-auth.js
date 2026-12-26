(function () {
  /** Clerk Core 3: clerk-js@6 + @clerk/ui (see clerk.com/docs/quickstarts/javascript). */
  const CLERK_JS_MAJOR = "6";
  const CLERK_UI_MAJOR = "1";

  function deriveClerkFrontendHost(publishableKey) {
    if (!publishableKey) {
      return null;
    }
    const parts = publishableKey.split("_");
    if (parts.length < 3) {
      return null;
    }
    try {
      let decoded = atob(parts[2]);
      if (decoded.endsWith("$")) {
        decoded = decoded.slice(0, -1);
      }
      decoded = decoded.trim();
      if (!decoded || !/^[a-z0-9.-]+$/i.test(decoded)) {
        return null;
      }
      return decoded;
    } catch (_err) {
      return null;
    }
  }

  function loadScript(src, attributes) {
    return new Promise(function (resolve, reject) {
      const script = document.createElement("script");
      script.async = true;
      script.crossOrigin = "anonymous";
      script.src = src;
      if (attributes) {
        Object.keys(attributes).forEach(function (key) {
          script.setAttribute(key, attributes[key]);
        });
      }
      script.onload = function () {
        resolve();
      };
      script.onerror = function () {
        reject(new Error("Failed to load script: " + src));
      };
      document.head.appendChild(script);
    });
  }

  function showLoadError(mount) {
    const msg = mount.dataset.loadError || "Unable to load authentication widget.";
    mount.className = "mt-4 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-900";
    mount.textContent = msg;
  }

  document.addEventListener("DOMContentLoaded", function () {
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

    const host = deriveClerkFrontendHost(publishableKey);
    if (!host) {
      showLoadError(mount);
      return;
    }

    const uiSrc = "https://" + host + "/npm/@clerk/ui@" + CLERK_UI_MAJOR + "/dist/ui.browser.js";
    const clerkSrc =
      "https://" + host + "/npm/@clerk/clerk-js@" + CLERK_JS_MAJOR + "/dist/clerk.browser.js";

    loadScript(uiSrc)
      .then(function () {
        return loadScript(clerkSrc, { "data-clerk-publishable-key": publishableKey });
      })
      .then(async function () {
        if (!window.Clerk) {
          showLoadError(mount);
          return;
        }
        await window.Clerk.load({
          ui: { ClerkUI: window.__internal_ClerkUICtor },
        });

        if (window.Clerk.isSignedIn) {
          if (serverAuthenticated) {
            window.location.assign(redirectUrl);
            return;
          }
          await window.Clerk.signOut();
        }

        mount.innerHTML = "";
        mount.className = "mt-5 w-full";
        window.Clerk.mountSignIn(mount, {
          fallbackRedirectUrl: redirectUrl,
          signUpFallbackRedirectUrl: redirectUrl,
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
              fontFamily: '"Instrument Sans", ui-sans-serif, system-ui, sans-serif',
            },
            elements: {
              rootBox: { width: "100%", maxWidth: "100%" },
              cardBox: {
                width: "100%",
                maxWidth: "100%",
                boxShadow: "none",
                border: "1px solid #e2e8f0",
                borderRadius: "1rem",
              },
              card: {
                width: "100%",
                maxWidth: "100%",
                boxShadow: "none",
                border: "none",
                backgroundColor: "#ffffff",
              },
              formButtonPrimary: {
                backgroundColor: "#4338ca",
                fontWeight: "500",
                boxShadow: "none",
              },
            },
          },
        });
      })
      .catch(function () {
        showLoadError(mount);
      });
  });
})();