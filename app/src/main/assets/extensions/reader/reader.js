/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

/* global Readability, isProbablyReaderable, browser */
(() => {
  "use strict";
  let port = null;
  let original = null;
  let originalScroll = 0;
  let showing = false;
  let busy = false;
  let controls = null;
  const preferences = { theme: "auto", fontSize: 20 };
  const themes = ["auto", "light", "sepia", "dark"];
  // Mods > Reading: the app sends these as fixed words; anything else falls back to the first (today's look).
  const allowedOptions = { font: ["serif", "sans", "mono"], spacing: ["normal", "tight", "loose"], width: ["medium", "narrow", "wide"] };
  const options = { font: "serif", spacing: "normal", width: "medium" };
  const loadedPreferences = browser.storage.local.get("readerPreferences").then(stored => {
    const saved = stored.readerPreferences;
    if (!saved) return;
    if (themes.includes(saved.theme)) preferences.theme = saved.theme;
    if (Number.isFinite(saved.fontSize)) preferences.fontSize = Math.max(16, Math.min(32, saved.fontSize));
  }).catch(() => {});

  function send(type, details = {}) {
    try { port?.postMessage({ type, ...details }); } catch (_) { /* A navigation can close the port. */ }
  }

  function readerable() {
    try { return showing || isProbablyReaderable(document); } catch (_) { return false; }
  }

  function element(tag, text, className) {
    const node = document.createElement(tag);
    if (text) node.textContent = text;
    if (className) node.className = className;
    return node;
  }

  function applyOptions(root) {
    root.dataset.readerFont = options.font;
    root.dataset.readerSpacing = options.spacing;
    root.dataset.readerWidth = options.width;
  }

  function setOptions(message) {
    for (const key of Object.keys(allowedOptions)) {
      const value = message?.[key];
      options[key] = typeof value === "string" && allowedOptions[key].includes(value) ? value : allowedOptions[key][0];
    }
    if (showing) applyOptions(document.documentElement);
  }

  function applyPreferences(root, save = false) {
    root.dataset.readerTheme = preferences.theme;
    applyOptions(root);
    root.style.setProperty("--reader-font-size", `${preferences.fontSize}px`);
    if (controls) {
      controls.smaller.disabled = preferences.fontSize <= 16;
      controls.larger.disabled = preferences.fontSize >= 32;
    }
    if (save) browser.storage.local.set({ readerPreferences: { ...preferences } }).catch(() => {});
  }

  function safeUrl(value, base, image = false) {
    if (image && /^data:image\/(png|jpeg|gif|webp|avif);base64,/i.test(value)) return value;
    try {
      const url = new URL(value, base);
      return ["http:", "https:"].includes(url.protocol) || (!image && url.protocol === "mailto:") ? url.href : null;
    } catch (_) { return null; }
  }

  // Readability extracts articles; it is not an HTML sanitizer. Import only inert article markup.
  function articleContent(html, base) {
    const parsed = new DOMParser().parseFromString(html, "text/html");
    const allowed = new Set(("p div section article aside header footer h1 h2 h3 h4 h5 h6 " +
      "blockquote ul ol li dl dt dd table thead tbody tfoot tr td th caption colgroup col " +
      "pre code b strong i em u s strike span a img picture source figure figcaption hr br " +
      "sub sup ruby rt rp details summary abbr time small ins del").split(" "));
    for (const node of Array.from(parsed.body.querySelectorAll("*"))) {
      const tag = node.localName;
      if (!allowed.has(tag)) {
        if (["script", "style", "iframe", "object", "embed", "svg", "math", "form", "template"].includes(tag)) node.remove();
        else node.replaceWith(...node.childNodes);
        continue;
      }
      const attributes = Array.from(node.attributes, attribute => [attribute.name, attribute.value]);
      for (const [name] of attributes) node.removeAttribute(name);
      for (const [name, value] of attributes) {
        if (["title", "lang", "dir", "id"].includes(name) || (tag === "img" && name === "alt")) node.setAttribute(name, value);
        else if ((tag === "a" && name === "href") || (tag === "img" && name === "src")) {
          const url = safeUrl(value, base, tag === "img");
          if (url) node.setAttribute(name, url);
        } else if (["colspan", "rowspan", "width", "height"].includes(name) && /^\d{1,4}$/.test(value)) node.setAttribute(name, value);
      }
      if (tag === "a") node.setAttribute("rel", "noopener noreferrer");
      if (tag === "img") node.setAttribute("loading", "lazy");
    }
    const content = element("article");
    for (const node of Array.from(parsed.body.childNodes)) content.append(document.importNode(node, true));
    return content;
  }

  async function showReader() {
    if (showing) { send("shown"); return; }
    if (busy) return;
    busy = true;
    try {
      await loadedPreferences;
      const article = new Readability(document.cloneNode(true)).parse();
      if (!article || !article.content) { send("failed"); return; }
      const base = document.baseURI;
      const root = element("html");
      root.dataset.zenReader = "true";
      root.lang = article.lang || document.documentElement.lang;
      root.dir = article.dir === "rtl" ? "rtl" : "ltr";
      const head = element("head");
      const viewport = element("meta");
      viewport.name = "viewport";
      viewport.content = "width=device-width, initial-scale=1";
      head.append(element("title", article.title || document.title), viewport);
      const body = element("body");
      const toolbar = element("nav", null, "zen-reader-toolbar");
      toolbar.setAttribute("aria-label", "Reader appearance");
      const smaller = element("button", "A−");
      const larger = element("button", "A+");
      smaller.type = larger.type = "button";
      smaller.setAttribute("aria-label", "Decrease text size");
      larger.setAttribute("aria-label", "Increase text size");
      const theme = element("select");
      theme.setAttribute("aria-label", "Reader theme");
      for (const [value, label] of [["auto", "System"], ["light", "Light"], ["sepia", "Sepia"], ["dark", "Dark"]]) {
        const option = element("option", label);
        option.value = value;
        theme.append(option);
      }
      theme.value = preferences.theme;
      smaller.addEventListener("click", () => { preferences.fontSize = Math.max(16, preferences.fontSize - 2); applyPreferences(root, true); });
      larger.addEventListener("click", () => { preferences.fontSize = Math.min(32, preferences.fontSize + 2); applyPreferences(root, true); });
      theme.addEventListener("change", () => { preferences.theme = theme.value; applyPreferences(root, true); });
      toolbar.append(smaller, larger, theme);
      const main = element("main");
      main.append(element("h1", article.title || document.title));
      if (article.byline) main.append(element("p", article.byline, "zen-reader-meta"));
      main.append(element("p", article.siteName || location.hostname, "zen-reader-meta"));
      const words = (article.textContent || "").trim().split(/\s+/u).filter(Boolean).length;
      const minutes = Math.max(1, Math.ceil(words / 200));
      main.append(element("p", `${minutes} min read`, "zen-reader-meta"), articleContent(article.content, base));
      body.append(toolbar, main);
      root.append(head, body);
      controls = { smaller, larger };
      applyPreferences(root);
      original = document.documentElement;
      originalScroll = window.scrollY;
      original.replaceWith(root);
      showing = true;
      window.scrollTo(0, 0);
      send("shown");
    } catch (_) {
      if (original && !showing) original = null;
      send("failed");
    } finally { busy = false; }
  }

  function hideReader() {
    if (busy) return;
    if (!showing || !original) { send("hidden"); return; }
    try {
      document.documentElement.replaceWith(original);
      original = null;
      showing = false;
      controls = null;
      window.scrollTo(0, originalScroll);
      send("hidden");
    } catch (_) { location.reload(); }
  }

  function connect() {
    if (!port) {
      const connection = browser.runtime.connectNative("zenReader");
      port = connection;
      connection.onMessage.addListener(message => {
        if (connection !== port) return;
        if (message?.type === "show") void showReader();
        else if (message?.type === "hide") hideReader();
        else if (message?.type === "options") setOptions(message);
      });
      connection.onDisconnect.addListener(() => { if (port === connection) port = null; });
    }
    send("readerable", { value: readerable() });
    if (showing) send("shown");
  }

  window.addEventListener("pagehide", () => {
    const previous = port;
    port = null;
    previous?.disconnect();
  });
  window.addEventListener("pageshow", connect);
  connect();
})();
