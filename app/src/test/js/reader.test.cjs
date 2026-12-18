/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const { test } = require("node:test");
const assets = path.resolve(__dirname, "../../main/assets/extensions/reader");
const source = fs.readFileSync(path.join(assets, "reader.js"), "utf8");

// Exercise the native-port protocol without Gecko or an external DOM dependency.
function page({ readable = true, storageFails = false, parseThrows = false } = {}) {
  const ports = [];
  const events = {};
  const clone = {};
  let parsedClone;
  let mutated = false;
  const document = {
    documentElement: { replaceWith() { mutated = true; } },
    cloneNode(deep) { assert.equal(deep, true); return clone; },
  };
  const context = {
    document,
    window: { addEventListener(name, handler) { events[name] = handler; } },
    browser: {
      storage: { local: { get: async () => {
        if (storageFails) throw Error("storage unavailable");
        return {};
      } } },
      runtime: { connectNative(name) {
        assert.equal(name, "zenReader");
        const port = {
          messages: [], disconnected: false,
          onMessage: { addListener(handler) { port.receive = handler; } },
          onDisconnect: { addListener(handler) { port.closed = handler; } },
          postMessage(message) { port.messages.push(JSON.parse(JSON.stringify(message))); },
          disconnect() { port.disconnected = true; port.closed(); },
        };
        ports.push(port);
        return port;
      } },
    },
    isProbablyReaderable(doc) { assert.equal(doc, document); return readable; },
    Readability: function(doc) {
      parsedClone = doc;
      this.parse = () => { if (parseThrows) throw Error("parse failed"); return null; };
    },
  };
  vm.runInNewContext(source, context);
  return { ports, events, clone, get parsedClone() { return parsedClone; }, get mutated() { return mutated; } };
}

const flush = () => new Promise(resolve => setImmediate(resolve));

test("extracted readerability script accepts article text and rejects short or footer content", () => {
  const check = require(path.join(assets, "Readability-readerable.js"));
  function documentWith(text, className = "article") {
    const paragraph = { textContent: text, className, id: "", style: {}, hasAttribute: () => false, matches: () => false };
    return { querySelectorAll: selector => selector === "div > br" ? [] : [paragraph] };
  }
  assert.equal(check(documentWith("Article sentence. ".repeat(120))), true);
  assert.equal(check(documentWith("Short text.")), false);
  assert.equal(check(documentWith("Footer sentence. ".repeat(120), "footer")), false);
});

test("manifest grants content messaging/storage and injects only top-level web pages", () => {
  const manifest = JSON.parse(fs.readFileSync(path.join(assets, "manifest.json"), "utf8"));
  assert.equal(manifest.browser_specific_settings.gecko.id, "reader@zen.browser");
  assert.equal(manifest.manifest_version, 2);
  for (const permission of ["nativeMessaging", "nativeMessagingFromContent", "geckoViewAddons", "storage"]) {
    assert.ok(manifest.permissions.includes(permission));
  }
  const script = manifest.content_scripts[0];
  assert.deepEqual(script.matches, ["http://*/*", "https://*/*"]);
  assert.equal(script.all_frames, false);
  assert.equal(script.run_at, "document_idle");
  assert.deepEqual(script.js, ["Readability-readerable.js", "Readability.js", "reader.js"]);
  for (const file of [...script.js, ...script.css]) assert.ok(fs.existsSync(path.join(assets, file)));
  assert.equal(manifest.browser_action, undefined);
});

test("reports readerability without changing the page", () => {
  for (const readable of [true, false]) {
    const fixture = page({ readable });
    assert.deepEqual(fixture.ports[0].messages, [{ type: "readerable", value: readable }]);
    assert.equal(fixture.mutated, false);
  }
});

test("null parse reports failure and parses a clone without changing the live document", async () => {
  const fixture = page();
  fixture.ports[0].receive({ type: "show" });
  await flush();
  assert.equal(fixture.parsedClone, fixture.clone);
  assert.deepEqual(fixture.ports[0].messages.at(-1), { type: "failed" });
  assert.equal(fixture.mutated, false);
});

test("storage or parsing errors still produce a failure response", async () => {
  for (const options of [{ storageFails: true }, { parseThrows: true }]) {
    const fixture = page(options);
    fixture.ports[0].receive({ type: "show" });
    await flush();
    assert.deepEqual(fixture.ports[0].messages.at(-1), { type: "failed" });
    assert.equal(fixture.mutated, false);
  }
});

test("pagehide disconnects and pageshow creates a new port, ignoring old commands", async () => {
  const fixture = page();
  const old = fixture.ports[0];
  fixture.events.pagehide();
  assert.equal(old.disconnected, true);
  fixture.events.pageshow();
  assert.equal(fixture.ports.length, 2);
  old.receive({ type: "show" });
  await flush();
  assert.equal(fixture.parsedClone, undefined);
  assert.deepEqual(fixture.ports[1].messages, [{ type: "readerable", value: true }]);
  fixture.ports[1].receive({ type: "hide" });
  assert.deepEqual(fixture.ports[1].messages.at(-1), { type: "hidden" });
});
