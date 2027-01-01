import {
  $,
  btn,
  icon,
  esc,
  point,
  state,
  num,
  duration,
  toast,
  geolocate,
  mobile,
  motion,
  example,
  coords,
} from './core.js';
import { makeAtlas } from './atlas.js';

export const mapShell = () => `<div id="map-view">
 <div id="map" aria-label="Interactive road map"></div>
 <div id="map-top"></div>
 <div class="map-tools">
  ${btn('layer', 'layers', 'Switch map style', 'tool')}
  ${btn('refit', 'scan', 'Fit map to trip', 'tool')}
  <div class="tool">${btn('zoom-in', 'plus', 'Zoom in')}${btn('zoom-out', 'minus', 'Zoom out')}</div>
  ${btn('locate', 'locate-fixed', 'Show my location', 'tool')}
 </div>
 <div id="map-bottom"></div>
</div>`;
function marker(p, html, cl, opts = {}) {
  return L.marker(point(p), {
    ...opts,
    icon: L.divIcon({ html, className: 'marker ' + cl, iconSize: [0, 0] }),
  });
}
export const stationStatus = (s) =>
  !s.status || s.status.toLowerCase() === 'unknown'
    ? 'Availability unverified'
    : s.status.replaceAll('_', ' ');
export const power = (s) => (s.powerKw ? num(s.powerKw) + ' kW' : 'Power unlisted');
export function mapView({ onStation, onPick } = {}) {
  const box = $('#map');
  const map = L.map(box, {
    zoomControl: false,
    attributionControl: false,
    zoomSnap: 0.1,
    zoomDelta: 1,
    minZoom: 3,
    maxZoom: 18,
    zoomAnimation: motion(),
    fadeAnimation: motion(),
    worldCopyJump: true,
  });
  const attribution = L.control.attribution({ prefix: false, position: 'bottomright' }).addTo(map);
  attribution.addAttribution(
    '© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
  );
  const trip = L.layerGroup().addTo(map);
  const coverage = L.layerGroup().addTo(map);
  function reach(segment) {
    coverage.clearLayers();
    if (!segment?.points.length) return;
    L.polyline(segment.points, { weight: 7, color: '#008977', interactive: false }).addTo(coverage);
    if (segment.limit) {
      L.circleMarker(segment.points.at(-1), {
        color: '#854300',
        fillColor: '#ffbf47',
        weight: 3,
        radius: 11,
        dashArray: '4 3',
        fillOpacity: 1,
      })
        .bindTooltip('Estimated range limit')
        .addTo(coverage);
    }
  }
  const extras = L.layerGroup().addTo(map);
  const stops = L.layerGroup().addTo(map);
  let bounds = [],
    activeLine = null,
    activeLoc = null,
    highlighted = null,
    cluster,
    atlas,
    gone = false,
    tripPins = [],
    path = [];
  const names = map.createPane('names');
  names.classList.add('leaflet-zoom-hide');
  names.style.pointerEvents = 'none';
  names.style.zIndex = '350';
  let labelFrame;
  function scheduleLabels() {
    cancelAnimationFrame(labelFrame);
    labelFrame = requestAnimationFrame(() => {
      if (gone) return;
      const pins = tripPins.map((m) => ({
        ...map.latLngToContainerPoint(m.getLatLng()),
        endpoint: true,
      }));
      const avoid = [...pins];
      for (const m of tripPins) {
        const { x, y } = map.latLngToContainerPoint(m.getLatLng());
        const tag = m.getElement()?.querySelector('.pin-name');
        if (!tag) continue;
        const left = m.getElement().classList.contains('to');
        tag.classList.toggle(
          'flip',
          left ? x < tag.offsetWidth + 22 : x + tag.offsetWidth + 22 > box.clientWidth,
        );
        const dir = left !== tag.classList.contains('flip') ? -1 : 1;
        for (let i = 22; i < 25 + tag.offsetWidth; i += 18) avoid.push({ x: x + dir * i, y: y - 18 });
      }
      const occupied = [...pins];
      // Offset only the marker artwork. Keep the actual routing coordinates unchanged.
      const offset = (x, y) => {
        if (!occupied.some((p) => Math.abs(p.x - x) < 33 && y > p.y - 44 && y < p.y + 24)) return 0;
        return (
          [42, -42, 80, -80].find(
            (dx) =>
              x + dx > 19 &&
              x + dx < box.clientWidth - 19 &&
              !occupied.some((p) => Math.abs(p.x - x - dx) < 33 && Math.abs(p.y - y) < 35),
          ) || 0
        );
      };
      stops.eachLayer((m) => {
        const { x, y } = map.latLngToContainerPoint(m.getLatLng());
        const symbol = m.getElement()?.querySelector('.stop-no');
        const shift = offset(x, y);
        if (symbol) symbol.style.translate = shift + 'px 0';
        occupied.push({ x: x + shift, y });
        avoid.push({ x: x + shift, y });
      });
      for (const b of box.querySelectorAll('.bolt')) {
        const pos = L.DomUtil.getPosition(b.parentNode);
        if (!pos) continue;
        const { x, y } = map.layerPointToContainerPoint(pos);
        // Offset densely clustered chargers from the draggable trip pins.
        const shift = offset(x, y);
        b.style.translate = shift + 'px 0';
        avoid.push({ x: x + shift, y });
      }
      if (streetVisible) names.replaceChildren();
      else atlas?.placeNames(map, path, avoid, names);
    });
  }
  const street = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
    zIndex: 2,
    maxZoom: 19,
    keepBuffer: 2,
  });
  const notice = $('#map-top');
  // Leave the local regional layer in place while the network layer loads.
  let failed = false,
    streetVisible = false;
  street.on('loading', () => {
    if (!gone) box.classList.add('loading-tiles');
  });
  street.on('tileload', () => {
    if (!gone && map.hasLayer(street) && !streetVisible) {
      streetVisible = true;
      scheduleLabels();
    }
  });
  street.on('load remove', () => {
    box.classList.remove('loading-tiles');
    if (!map.hasLayer(street)) streetVisible = false;
  });
  street.on('tileerror', () => {
    if (!gone && !failed && map.hasLayer(street)) {
      failed = true;
      toast('Street map unavailable. Check your connection or zoom out.');
    }
  });
  function applyBase() {
    if (gone) return;
    const center = map.getCenter();
    const region = center.lat > 21 && center.lat < 39 && center.lng > 58 && center.lng < 80;
    const streets = state.street || !region || map.getZoom() > 9.3 || map.getZoom() < 5;
    if (atlas) {
      if (!region || map.getZoom() > 12 || map.getZoom() < 5) atlas.remove();
      else atlas.addTo(map);
    }
    if (streets) street.addTo(map);
    else {
      street.remove();
      streetVisible = false;
    }
    scheduleLabels();
    $('#layer').classList.toggle('active', state.street);
    $('#layer').title = state.street ? 'Use regional overview' : 'Use street map';
  }
  function fit(points = bounds, animate = false, limit = 14) {
    const desk = !mobile(),
      h = box.clientHeight,
      w = box.clientWidth;
    const left = desk ? Math.min(w * 0.51, ($('.panel')?.offsetWidth || 385) + 56) : 24;
    const corner = desk ? Math.min(114, h * 0.16) : Math.min(90, h * 0.26);
    if (!points.length)
      points = [
        [24.6, 62.8],
        [36.0, 75.2],
      ];
    map.fitBounds(points, {
      paddingTopLeft: [left, corner],
      paddingBottomRight: [desk ? 88 : 54, desk ? Math.min(113, h * 0.165) : Math.min(93, h * 0.26)],
      maxZoom: limit,
      animate: animate && motion(),
    });
  }
  function pin(p, which, draggable = true) {
    if (!p) return;
    const name =
      p.name === coords(p)
        ? which === 'from'
          ? 'Start'
          : 'Destination'
        : p.name?.split(',')[0] || coords(p);
    const m = marker(
      p,
      `<span class="pin-dot"></span><span class="pin-name">${esc(name)}</span>`,
      which,
      { title: p.name, draggable: draggable && !!onPick, zIndexOffset: 900, riseOnHover: true },
    );
    if (onPick)
      m.on('dragend', () => {
        const { lat, lng } = m.getLatLng();
        onPick({ latitude: lat, longitude: lng }, which);
      });
    m.addTo(trip);
    tripPins.push(m);
  }
  function road(points) {
    if (points.length < 2) return;
    const opts = {
      color: '#fff',
      opacity: 0.94,
      weight: 10,
      interactive: false,
      lineJoin: 'round',
      lineCap: 'round',
    };
    L.polyline(points, opts).addTo(trip);
    L.polyline(points, { ...opts, color: '#254bd7', weight: 7.5 }).addTo(trip);
    const path = L.polyline(points, {
      ...opts,
      color: '#4077ff',
      weight: 4.7,
      className: 'road-line',
    }).addTo(trip);
    if (motion() && path.getElement()) {
      const el = path.getElement(),
        len = el.getTotalLength();
      el.animate(
        [
          { strokeDasharray: len + ' ' + len, strokeDashoffset: len },
          { strokeDasharray: len + ' ' + len, strokeDashoffset: 0 },
        ],
        { duration: 900, easing: 'ease-out' },
      );
    }
  }
  let frame, vehicle;
  function stopReplay() {
    cancelAnimationFrame(frame);
    vehicle?.remove();
    vehicle = null;
    if (!gone && $('#play')) {
      $('#play').innerHTML = icon('play', 17);
      $('#play').setAttribute('aria-label', 'Play route animation');
    }
  }
  function toggleReplay(points) {
    if (vehicle) {
      stopReplay();
      return;
    }
    fit();
    // Arc length gives steady motion even through densely sampled bends.
    const samples = [0];
    for (let i = 1; i < points.length; i++)
      samples.push(samples[i - 1] + map.distance(points[i - 1], points[i]));
    const distance = samples.at(-1);
    if (!distance) return;
    const play = $('#play');
    play.innerHTML = icon('x', 17);
    play.setAttribute('aria-label', 'Stop route animation');
    vehicle = L.marker(points[0], {
      icon: L.divIcon({ className: 'drive', html: icon('navigation-2', 22), iconSize: [37, 37] }),
      interactive: false,
      zIndexOffset: 1800,
    }).addTo(map);
    const start = performance.now();
    let i = 1;
    function tick(now) {
      if (gone || !vehicle) return;
      const t = Math.min(1, Math.max(0, (now - start) / 11000));
      const target = distance * t;
      while (i < samples.length - 1 && samples[i] < target) i++;
      const factor = (target - samples[i - 1]) / (samples[i] - samples[i - 1] || 1);
      const a = points[i - 1],
        b = points[i];
      vehicle.setLatLng([a[0] + (b[0] - a[0]) * factor, a[1] + (b[1] - a[1]) * factor]);
      const back = points[Math.max(0, i - 5)],
        ahead = points[Math.min(i + 3, points.length - 1)];
      const angle = Math.atan2(ahead[1] - back[1], ahead[0] - back[0]);
      vehicle.getElement().firstElementChild.style.rotate = angle + 'rad';
      if (t < 1) frame = requestAnimationFrame(tick);
      else stopReplay();
    }
    frame = requestAnimationFrame(tick);
  }
  function draw(from, to, result, preview, legClick, stopClick) {
    stopReplay();
    highlighted = null;
    trip.clearLayers();
    extras.clearLayers();
    stops.clearLayers();
    tripPins = [];
    const points = result?.geometry?.map(point) ?? preview?.points ?? [];
    path = points;
    bounds = [...points, ...[from, to].filter(Boolean).map(point)];
    fit();
    road(points);
    scheduleLabels();
    pin(from, 'from', !result);
    pin(to, 'to', !result);
    const bottom = $('#map-bottom');
    if (preview || points.length) {
      bottom.innerHTML = `<button class="map-summary" id="map-summary" title="Show whole route">${icon('route', 18)}<span>${preview ? 'Road preview' : result.journeyPossible ? 'Planned trip' : 'Direct road'}</span><i></i><strong>${num(preview?.distance ?? result.totalDistanceKm, 1)} km</strong><span class="dot"></span>${esc(duration(preview?.duration ?? result.drivingDurationMinutes))}</button><button type="button" id="play" class="icon-btn tool" aria-label="Play route animation" title="Play route animation">${icon('play', 17)}</button>`;
      $('#play').onclick = () => toggleReplay(points);
      $('#map-summary').onclick = () => fit(bounds, true);
    } else bottom.innerHTML = '';
    result?.chargingStops.forEach((s, i) => {
      marker(s, '<span class="stop-no">' + (i + 1) + '</span>', 'charge-stop', {
        title: s.stationName,
        stationId: s.stationId,
        zIndexOffset: 800,
      })
        .on('click', () =>
          stopClick
            ? stopClick(s)
            : legClick(result.legs.findIndex((l) => l.destinationNodeId === 'CHARGER_' + s.stationId)),
        )
        .addTo(stops);
    });
  }
  function highlight(leg) {
    extras.clearLayers();
    highlighted = null;
    if (!leg) {
      fit(bounds, true);
      return;
    }
    const pts = leg.geometry.map(point);
    highlighted = pts;
    L.polyline(pts, { weight: 7, color: '#8355d9', opacity: 1 }).addTo(extras);
    fit(pts, true);
  }
  const priority = L.layerGroup().addTo(map);
  function lastStop(id) {
    stops.eachLayer((m) =>
      m.getElement()?.classList.toggle('farthest-pin', id != null && m.options.stationId === id),
    );
  }
  function stations(items) {
    priority.clearLayers();
    if (cluster) map.removeLayer(cluster);
    cluster = L.markerClusterGroup({
      maxClusterRadius: mobile() ? 34 : 38,
      showCoverageOnHover: false,
      animate: motion(),
      spiderfyDistanceMultiplier: 1.6,
      iconCreateFunction: (g) =>
        L.divIcon({
          className: 'marker charger',
          html: `<span class="bolt cluster ${g.getAllChildMarkers().some((m) => m.options.tone === 'last') ? 'last' : g.getAllChildMarkers().some((m) => m.options.tone === 'in') ? 'in' : g.getAllChildMarkers().some((m) => m.options.tone === 'out') ? 'out' : g.getAllChildMarkers()[0]?.options.tone || ''}">${icon('zap', 14)}${g.getChildCount()}</span>`,
          iconSize: [0, 0],
        }),
    });
    const markers = items.map((s) => {
      const m = marker(s, `<span class="bolt ${s.tone || ''}">${icon('zap', 16)}</span>`, 'charger', {
        title: s.name,
        tone: s.tone,
        riseOnHover: true,
      });
      m.bindTooltip(esc(s.name) + ' · ' + esc(power(s)), { direction: 'top', offset: [0, -16] });
      m.on('click', () => onStation?.(s));
      if (s.last) {
        m.setZIndexOffset(720);
        m.addTo(priority);
        return null;
      }
      return m;
    });
    cluster.addLayers(markers.filter(Boolean));
    cluster.on('animationend spiderfied unspiderfied', scheduleLabels);
    cluster.addTo(map);
    scheduleLabels();
  }
  function focus(p, z = 14) {
    const m = point(p);
    fit([m], true, z);
    if (activeLine) map.removeLayer(activeLine);
    activeLine = L.circleMarker(m, {
      radius: 23,
      color: '#00ab80',
      weight: 2,
      fillOpacity: 0.14,
      interactive: false,
    }).addTo(map);
  }
  function setBounds(points) {
    if (activeLine) activeLine.remove();
    bounds = points;
    fit();
  }
  function resize() {
    if (!gone) {
      map.invalidateSize({ animate: false });
      fit(highlighted ?? bounds);
    }
  }
  fit();
  makeAtlas()
    .then((layer) => {
      if (!gone) {
        atlas = layer;
        applyBase();
      }
    })
    .catch(() => {
      if (!gone) {
        state.street = true;
        applyBase();
      }
    });
  map.on('moveend', applyBase);
  map.on('zoomend', scheduleLabels);
  if (onPick)
    map.on('click', (ev) => onPick({ latitude: ev.latlng.lat, longitude: ev.latlng.wrap().lng }));
  $('#zoom-in').onclick = () => map.zoomIn();
  $('#zoom-out').onclick = () => map.zoomOut();
  $('#refit').onclick = () => {
    extras.clearLayers();
    highlighted = null;
    fit(bounds, true);
  };
  $('#layer').onclick = () => {
    state.street = !state.street;
    applyBase();
    toast(state.street ? 'Street map' : 'Regional map with automatic street detail');
  };
  $('#locate').onclick = async () => {
    try {
      const p = await geolocate();
      if (gone) return;
      if (activeLoc) activeLoc.remove();
      activeLoc = L.circleMarker(point(p), {
        color: '#fff',
        weight: 3,
        radius: 9,
        fillColor: '#325af5',
        fillOpacity: 1,
      }).addTo(map);
      fit([point(p)], true, 14);
    } catch (e) {
      toast(e.message);
    }
  };
  let timer;
  const ro = new ResizeObserver(() => {
    clearTimeout(timer);
    timer = setTimeout(resize, 150);
  });
  ro.observe(box);
  return {
    map,
    draw,
    lastStop,
    reach,
    stations,
    focus,
    fit,
    setBounds,
    highlight,
    notice,
    lock(disabled) {
      if (!state.result) for (const m of tripPins) m.dragging?.[disabled ? 'disable' : 'enable']();
    },
    dispose() {
      gone = true;
      stopReplay();
      ro.disconnect();
      clearTimeout(timer);
      map.remove();
    },
  };
}
export async function roadPreview() {
  const { from, to } = state.draft;
  if (
    ![from, to].every(
      (p, i) => p && p.latitude === example[i].latitude && p.longitude === example[i].longitude,
    )
  )
    return null;
  try {
    return await fetch('data/preview.json').then((r) => r.json());
  } catch {
    return null;
  }
}