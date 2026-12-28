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

  function attachLogoutHandler() {
    document.querySelectorAll("form[data-clerk-logout]").forEach(function (form) {
      form.addEventListener("submit", async function (event) {
        if (form.dataset.clerkSignedOut === "true" || !window.Clerk || !window.Clerk.isSignedIn) {
          return;
        }
        event.preventDefault();
        try {
          await window.Clerk.signOut();
        } catch (_err) {
          // Continue server-side logout even if Clerk signOut fails.
        }
        form.dataset.clerkSignedOut = "true";
        form.submit();
      });
    });
  }

  function startSessionKeepalive(keepalive) {
    const publishableKey = keepalive.dataset.clerkPublishableKey;
    const host = deriveClerkFrontendHost(publishableKey);
    if (!publishableKey || !host) {
      return;
    }
    const clerkSrc =
      "https://" + host + "/npm/@clerk/clerk-js@" + CLERK_JS_MAJOR + "/dist/clerk.browser.js";
    loadScript(clerkSrc, { "data-clerk-publishable-key": publishableKey })
      .then(async function () {
        if (!window.Clerk) {
          return;
        }
        await window.Clerk.load();
        attachLogoutHandler();
        const refreshToken = async function () {
          if (window.Clerk && window.Clerk.session) {
            try {
              await window.Clerk.session.getToken({ skipCache: true });
            } catch (_err) {
              // Ignore transient network errors; next tick will retry.
            }
          }
        };
        setInterval(refreshToken, 45000);
        document.addEventListener("visibilitychange", function () {
          if (document.visibilityState === "visible") {
            refreshToken();
          }
        });
      })
      .catch(function () {
        // Non-blocking keepalive.
      });
  }

  function attachDemoEmailFill(mount) {
    const container = document.getElementById("ig-demo-role-fill");
    if (!container) {
      return;
    }
    const status = document.getElementById("ig-demo-fill-status");
    const nativeSetter = Object.getOwnPropertyDescriptor(
      window.HTMLInputElement.prototype,
      "value"
    ).set;

    container.querySelectorAll("button[data-demo-email]").forEach(function (btn) {
      btn.addEventListener("click", function () {
        const email = btn.dataset.demoEmail;
        if (!email) {
          return;
        }
        const input = mount.querySelector(
          'input[name="identifier"], input[type="email"], input[name="emailAddress"]'
        );
        if (input && nativeSetter) {
          nativeSetter.call(input, email);
          input.dispatchEvent(new Event("input", { bubbles: true }));
          input.dispatchEvent(new Event("change", { bubbles: true }));
          input.focus();
        }
        if (navigator.clipboard && navigator.clipboard.writeText) {
          navigator.clipboard.writeText(email).catch(function () {});
        }
        if (status) {
          status.textContent = email;
        }
      });
    });
  }

  document.addEventListener("DOMContentLoaded", function () {
    const keepalive = document.getElementById("clerk-session-keepalive");
    if (keepalive) {
      startSessionKeepalive(keepalive);
    }

    const mount = document.getElementById("clerk-sign-in");
    if (!mount) {
      return;
    }
    attachDemoEmailFill(mount);
    const publishableKey = mount.dataset.clerkPublishableKey;
    const defaultRedirect = (document.body.dataset.contextPath || "/immogest") + "/accueil";
    const rawRedirect = mount.dataset.redirectUrl || defaultRedirect;
    const redirectUrl = rawRedirect.startsWith("http")
      ? rawRedirect
      : window.location.origin + (rawRedirect.startsWith("/") ? rawRedirect : "/" + rawRedirect);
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
          localization: window.ImmoGestLocales && window.ImmoGestLocales[document.documentElement.lang === "en" ? "en" : "fr"],
        });

        if (window.Clerk.isSignedIn) {
          if (window.Clerk.session) {
            try {
              await window.Clerk.session.getToken({ skipCache: true });
            } catch (_err) {
              // Proceed to redirect if session already refreshed cookie.
            }
          }
          window.location.assign(redirectUrl);
          return;
        }

        mount.innerHTML = "";
        mount.className = "ig-clerk-widget";

        const ctxPath = document.body.dataset.contextPath || "/immogest";
        const authPath = window.location.origin + (ctxPath.startsWith("/") ? ctxPath : "/" + ctxPath) + "/connexion";
        const signInUrl = authPath;
        const signUpUrl = authPath + "?mode=signup";
        const isSignUpMode = new URLSearchParams(window.location.search).get("mode") === "signup";
        const sharedAppearance = {
          layout: {
            unsafe_disableDevelopmentModeWarnings: true,
          },
          variables: {
            colorPrimary: "#963f2e",
            colorText: "#252722",
            colorTextSecondary: "#565a53",
            colorBackground: "#faf9f6",
            colorInputBackground: "#faf9f6",
            colorInputText: "#252722",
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
              border: "none",
              borderRadius: "0",
            },
            header: { display: "none" },
            card: {
              width: "100%",
              maxWidth: "100%",
              boxShadow: "none",
              border: "none",
              backgroundColor: "transparent",
            },
            formButtonPrimary: {
              backgroundColor: "#963f2e",
              backgroundImage: "none",
              minHeight: "48px",
              fontWeight: "500",
              boxShadow: "none",
            },
          },
        };

        if (isSignUpMode && typeof window.Clerk.mountSignUp === "function") {
          window.Clerk.mountSignUp(mount, {
            signInUrl: signInUrl,
            forceRedirectUrl: redirectUrl,
            fallbackRedirectUrl: redirectUrl,
            appearance: sharedAppearance,
          });
        } else {
          window.Clerk.mountSignIn(mount, {
            signUpUrl: signUpUrl,
            forceRedirectUrl: redirectUrl,
            signUpForceRedirectUrl: redirectUrl,
            fallbackRedirectUrl: redirectUrl,
            signUpFallbackRedirectUrl: redirectUrl,
            appearance: sharedAppearance,
          });
        }
      })
      .catch(function () {
        showLoadError(mount);
      });
  });
})();