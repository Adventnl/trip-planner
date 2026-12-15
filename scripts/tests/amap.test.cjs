const { readFileSync } = require("node:fs");
const { runInNewContext } = require("node:vm");
const assert = require("node:assert/strict");
const { test } = require("node:test");

test("starts a 2D map and forwards a map tap with GCJ-02 coordinates", () => {
    const events = [];
    const handlers = {};
    let configuration;
    class Map {
        constructor(_target, options) { configuration = options; }
        on(event, callback) { handlers[event] = callback; }
    }
    let attach;
    const window = {
        AMap: { Map },
        addEventListener: (_event, callback) => { attach = callback; },
        removeEventListener: () => {}
    };
    const document = { createElement: () => ({}), head: { append: node => node.onload() } };
    const script = readFileSync("app/src/main/assets/amap.js", "utf8");
    runInNewContext(script, { window, document, atlasConfig: { key: "fixture", code: "fixture", center: "121.48,31.23" } });
    assert.equal(configuration.viewMode, "2D");
    assert.equal(window.forbidenWebGL, true);
    assert.equal(configuration.showBuildingBlock, false);
    attach({ data: "day-atlas-map", ports: [{ postMessage: message => events.push(JSON.parse(message)) }] });
    handlers.click({ lnglat: { lng: 121.49, lat: 31.24 } });
    assert.deepEqual(events, [{ event: "ready" }, { event: "tap", point: { lng: 121.49, lat: 31.24 }, pinId: null }]);
});
