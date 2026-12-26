document.addEventListener("DOMContentLoaded", () => {
  const ctx = document.body.dataset.contextPath || "";
  const wsScheme = window.location.protocol === "https:" ? "wss://" : "ws://";
  const wsOrigin = wsScheme + window.location.host + ctx;

  function escapeHtml(str) {
    const div = document.createElement("div");
    div.textContent = str == null ? "" : String(str);
    return div.innerHTML;
  }

  const resContainer = document.querySelector("[data-ws-residence-id]");
  if (resContainer && resContainer.dataset.wsResidenceId) {
    const resId = resContainer.dataset.wsResidenceId;
    const feedList = resContainer.querySelector("[data-residence-feed-list]");
    const postForm = resContainer.querySelector("[data-ws-residence-form]");
    const ws = new WebSocket(wsOrigin + "/ws/residences/" + encodeURIComponent(resId));

    ws.addEventListener("message", (event) => {
      try {
        const msg = JSON.parse(event.data);
        if (msg.type === "MESSAGE" && msg.data && feedList) {
          const item = document.createElement("article");
          item.className = "rounded-xl border border-slate-200 bg-slate-50 p-4 space-y-1.5";
          item.innerHTML =
            "<div class=\"flex items-center justify-between gap-2\">" +
            "<h3 class=\"text-sm font-bold text-slate-900\">" + escapeHtml(msg.data.titre) + "</h3>" +
            "<span class=\"text-xs text-slate-500\">" + escapeHtml(msg.data.auteurNom) + "</span>" +
            "</div>" +
            "<p class=\"text-sm text-slate-700\">" + escapeHtml(msg.data.contenu) + "</p>";
          feedList.prepend(item);
        } else if (msg.type === "ACK") {
          const badge = resContainer.querySelector("[data-ack-count-for=\"" + msg.messageId + "\"]");
          if (badge) {
            badge.textContent = String(msg.nombreAccuses);
          }
        }
      } catch (_ignored) {
        // Ignore malformed payloads.
      }
    });

    if (postForm) {
      postForm.addEventListener("submit", (event) => {
        if (ws.readyState !== WebSocket.OPEN) {
          return;
        }
        event.preventDefault();
        const titleInput = postForm.querySelector("[name='titre']");
        const bodyInput = postForm.querySelector("[name='contenu']");
        ws.send(JSON.stringify({
          type: "MESSAGE",
          titre: titleInput ? titleInput.value : "",
          contenu: bodyInput ? bodyInput.value : ""
        }));
        if (titleInput) titleInput.value = "";
        if (bodyInput) bodyInput.value = "";
      });
    }
  }

  const chatContainer = document.querySelector("[data-ws-bail-id]");
  if (chatContainer && chatContainer.dataset.wsBailId) {
    const bailId = chatContainer.dataset.wsBailId;
    const chatList = chatContainer.querySelector("[data-chat-messages-list]");
    const chatForm = chatContainer.querySelector("[data-ws-chat-form]");
    const ws = new WebSocket(wsOrigin + "/ws/chat/" + encodeURIComponent(bailId));

    ws.addEventListener("message", (event) => {
      try {
        const msg = JSON.parse(event.data);
        if (msg.type === "CHAT" && msg.data && chatList) {
          const item = document.createElement("div");
          item.className = "rounded-xl border border-slate-200 bg-slate-50 px-4 py-2.5 text-sm";
          item.innerHTML =
            "<div class=\"flex items-center justify-between text-xs text-slate-500\">" +
            "<strong class=\"text-slate-900\">" + escapeHtml(msg.data.expediteurNom) + "</strong>" +
            "<span>" + escapeHtml(msg.data.dateEnvoi) + "</span>" +
            "</div>" +
            "<p class=\"mt-1 text-slate-800\">" + escapeHtml(msg.data.contenu) + "</p>";
          chatList.prepend(item);
        }
      } catch (_ignored) {
        // Ignore malformed payloads.
      }
    });

    if (chatForm) {
      chatForm.addEventListener("submit", (event) => {
        if (ws.readyState !== WebSocket.OPEN) {
          return;
        }
        event.preventDefault();
        const input = chatForm.querySelector("[name='contenu']");
        if (!input || !input.value.trim()) {
          return;
        }
        ws.send(JSON.stringify({ contenu: input.value }));
        input.value = "";
      });
    }
  }

  const notifBox = document.querySelector("[data-live-notifications]");
  if (notifBox) {
    const notifList = notifBox.querySelector("[data-live-notifications-list]");
    const ws = new WebSocket(wsOrigin + "/ws/notifications");
    ws.addEventListener("message", (event) => {
      try {
        const notif = JSON.parse(event.data);
        if (notifList) {
          notifList.setAttribute("aria-live", "polite");
          const li = document.createElement("li");
          li.className = "rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-2 text-xs text-indigo-950";
          li.textContent = (notif.titre ? notif.titre + " — " : "") + (notif.contenu || event.data);
          notifList.prepend(li);
          while (notifList.children.length > 20) {
            notifList.removeChild(notifList.lastElementChild);
          }
        }
      } catch (_ignored) {
        // Ignore malformed payloads.
      }
    });
  }
});
