(() => {
    let port;
    const pending = [];
    function attach(event) {
        if (event.data !== "day-atlas-map" || !event.ports[0]) return;
        port = event.ports[0];
        window.removeEventListener("message", attach);
        pending.splice(0).forEach(message => port.postMessage(message));
    }
    window.addEventListener("message", attach);
    function emit(payload) {
        const message = JSON.stringify(payload);
        if (port) port.postMessage(message);
        else if (pending.length < 4) pending.push(message);
    }
    const point = coordinate => {
        if (!coordinate) return null;
        const lng = Number(coordinate.getLng?.() ?? coordinate.lng ?? coordinate[0]);
        const lat = Number(coordinate.getLat?.() ?? coordinate.lat ?? coordinate[1]);
        return Number.isFinite(lng) && Number.isFinite(lat) ? {lng, lat} : null;
    };
    const coord = p => [p.lng, p.lat];
    function initialize() {
        const A = window.AMap;
        if (!A?.Map) { emit({event: "failed"}); return; }
        let map;
        try {
            map = new A.Map("map", {
                viewMode: "2D", mapStyle: "amap://styles/whitesmoke", zoom: 13, center: atlasConfig.center.split(",").map(Number),
                pitch: 0, rotateEnable: false, pitchEnable: false, showBuildingBlock: false,
                showIndoorMap: false, features: ["bg", "road", "point"], animateEnable: false,
                jogEnable: false, resizeEnable: true, doubleClickZoom: false
            });
        } catch (_) { emit({event: "failed"}); return; }
        let overlays = [];
        let editing = false;
        let lastOverlayScene = "";
        function tap(location, pinId = null) {
            const p = point(location);
            if (p) emit({event: "tap", point: p, pinId});
        }
        function area(location) {
            const style = {strokeColor: "#0066cc", strokeWeight: 2, fillColor: "#0066cc",
                fillOpacity: .17, bubble: true};
            if (location.shape === "Circle") {
                overlays.push(new A.Circle({...style, center: coord(location.point), radius: location.radius}));
            } else if (location.shape === "Polygon" && location.vertices.length >= 2) {
                const options = {...style, path: location.vertices.map(coord)};
                overlays.push(location.vertices.length === 2 ? new A.Polyline(options) : new A.Polygon(options));
            }
        }
        function pin(location, name, id, hotel, active) {
            area(location);
            const content = document.createElement("span");
            content.className = "pin" + (active || location.shape === "Area" ? " active" : "");
            content.style.setProperty("--pin", hotel ? "#1d1d1f" : "#0066cc");
            content.append(document.createElement("i"));
            if (id) {
                content.setAttribute("role", "button");
                content.setAttribute("aria-label", name);
                content.tabIndex = 0;
                content.addEventListener("keydown", event => {
                    if (!editing && (event.key === "Enter" || event.key === " ")) {
                        event.preventDefault();
                        tap(location.point, id);
                    }
                });
            }
            const marker = new A.Marker({position: coord(location.point), title: name, content, anchor: "center"});
            marker.on("click", () => tap(location.point, editing ? null : id));
            overlays.push(marker);
        }
        function render(scene) {
            editing = scene.editing;
            const next = JSON.stringify(scene);
            if (next === lastOverlayScene) return;
            lastOverlayScene = next;
            if (overlays.length) map.remove(overlays);
            overlays = [];
            for (const part of scene.routes) {
                if (part.path.length < 2) continue;
                overlays.push(new A.Polyline({path: part.path.map(coord), strokeWeight: 5,
                    strokeColor: "#0066cc", strokeStyle: part.mode === "Walk" ? "dashed" : "solid", bubble: true}));
            }
            for (const item of scene.pins) pin(item.location, item.name, item.id, item.hotel, item.id === scene.selected);
            if (scene.draft) {
                pin(scene.draft, "Selected location", null, false, true);
                for (const vertex of scene.draft.vertices) {
                    overlays.push(new A.CircleMarker({center: coord(vertex), radius: 4, fillColor: "#0066cc",
                        fillOpacity: 1, strokeWeight: 0, bubble: true}));
                }
            }
            if (overlays.length) map.add(overlays);
        }

        map.on("click", event => tap(event.lnglat));
        window.atlas = {
            render,
            fit: ([sw, ne]) => map.setBounds(new A.Bounds(new A.LngLat(...coord(sw)), new A.LngLat(...coord(ne))), true, [40, 40, 45, 65]),
            focus: p => map.setCenter(coord(p), true),
            zoom: inward => map.setZoom(map.getZoom() + (inward ? 1 : -1), true)
        };
        emit({event: "ready"});
    }

    window.forbidenWebGL = true;
    window._AMapSecurityConfig = atlasConfig.proxy ? {serviceHost: atlasConfig.proxy} : {securityJsCode: atlasConfig.code};
    const script = document.createElement("script");
    script.src = "https://webapi.amap.com/maps?v=2.0&key=" + encodeURIComponent(atlasConfig.key);
    script.onload = initialize;
    script.onerror = () => emit({event: "failed"});
    document.head.append(script);
})();
