import { $, all, api, current, duration, esc, icon, modal, num, point, range, state } from './core.js';
import { power, stationStatus } from './map.js';
import { stationDetails } from './stations.js';

export function tripBody(d, pins = d.pins || []) {
  const electric = current().type !== 'PETROL';
  return {
    vehicleId: current().id,
    currentEnergyPercentage: d.level,
    startLatitude: d.from.latitude,
    startLongitude: d.from.longitude,
    destinationLatitude: d.to.latitude,
    destinationLongitude: d.to.longitude,
    radiusKm: d.radius,
    preferFewestStops: !d.shortest,
    viaStationIds: electric ? pins : [],
    reservePercent: electric ? d.reserve || 0 : 0,
  };
}

// Scale each leg independently to its road distance. Never draw a straight radius circle.
export function rangePath(legs, budget, distance) {
  const points = [];
  for (const leg of legs) {
    const line = leg.geometry.map(point);
    if (line.length < 2) continue;
    if (budget >= leg.distanceKm) {
      points.push(line[0]);
      for (let i = 1; i < line.length; i++) points.push(line[i]);
      budget -= leg.distanceKm;
      continue;
    }
    const lengths = line.slice(1).map((b, i) => distance(line[i], b));
    let left = (lengths.reduce((a, b) => a + b, 0) * Math.max(0, budget)) / leg.distanceKm;
    points.push(line[0]);
    for (let i = 0; i < lengths.length; i++) {
      const len = lengths[i],
        a = line[i],
        b = line[i + 1];
      if (len && left <= len) {
        points.push(a.map((v, k) => v + ((b[k] - v) * left) / len));
        return { points, limit: true };
      }
      points.push(b);
      left -= len;
    }
    return { points, limit: true };
  }
  return { points, limit: false };
}

const labels = {
  IN: 'Reachable',
  OUT: 'Out of range',
  RESERVE: 'Below reserve',
  NO_ROAD: 'No road connection',
  UNKNOWN: 'Road data unavailable',
};
export function chargerPlan(view, r, reroute) {
  const root = $('#charger-plan'),
    d = state.draft,
    v = current();
  const stops = r.chargingStops;
  const pending = new AbortController();
  const cache = new Map();
  let index = 0,
    rows = [],
    serial = 0,
    others = false;
  const planned = (s) => stops.findIndex((x) => x.stationId === s.id);
  const isNext = (s) => planned(s) === index;
  const title = (s) => (s.last ? 'Last reachable' : labels[s.reach]);
  const source = () => (index ? stops[index - 1].stationName : d.from.name.split(',')[0]);
  const prefix = () => stops.slice(0, index).map((x) => x.stationId);
  const overlay = () => {
    const ids = new Set([...stops.map((x) => x.stationId), ...rows.map((s) => s.id)]);
    const extras = others
      ? state.stations
          .filter((s) => s.type?.trim().toLowerCase() === 'public' && !ids.has(s.id))
          .map((s) => ({ ...s, tone: 'other' }))
      : [];
    view.stations([...rows.filter((s) => planned(s) < 0), ...extras]);
  };
  const toggle = $('#show-chargers');
  toggle.onclick = () => {
    others = !others;
    toggle.setAttribute('aria-checked', String(others));
    overlay();
  };
  function details(s) {
    const ok = s.reach === 'IN';
    const name = esc(s.name);
    const stats = [
      ['Road from ' + source(), s.roadKm == null ? 'Unknown' : num(s.roadKm) + ' km'],
      ['Drive time', s.minutes == null ? 'Unknown' : duration(s.minutes)],
      [
        'Arrival if leaving now',
        s.minutes == null
          ? 'Unknown'
          : new Date(Date.now() + s.minutes * 60000).toLocaleTimeString('en-PK', {
              timeZone: 'Asia/Karachi',
              hour: '2-digit',
              minute: '2-digit',
            }) + ' PKT',
      ],
      ['Energy needed', s.requiredKwh == null ? 'Unknown' : num(s.requiredKwh, 2) + ' kWh'],
      [
        'Arrival without charging',
        s.arrivalKwh == null ? '—' : num(s.arrivalKwh, 2) + ' kWh · ' + num(s.arrivalPercent, 1) + '%',
      ],
      ['Charge to full', s.chargeKwh == null ? '—' : num(s.chargeKwh, 2) + ' kWh'],
      ['Ideal time at rated power', s.idealMinutes == null ? 'Unknown' : duration(s.idealMinutes)],
      [
        'Via vs direct road',
        s.detourKm == null ? 'Unknown' : (s.detourKm >= 0 ? '+' : '') + num(s.detourKm, 2) + ' km',
      ],
      ['Distance from route', num(s.offsetKm, 2) + ' km'],
    ];
    const dlg = modal(
      'Charger estimate',
      `<div class="stack"><div><h2>${name}</h2>
    <p>${esc(s.city)} · ${power(s)} · ${esc(stationStatus(s))}</p></div>
    <strong class="tag">${title(s)}${isNext(s) ? ' · Planned stop' : ''}</strong>
    <dl>${stats.map(([a, b]) => `<div><dt>${esc(a)}</dt><dd>${esc(b)}</dd></div>`).join('')}</dl>
    <small>Road difference compares the drive via this charger with the direct drive to your destination. Charging time assumes constant rated power. Actual charging may take longer.</small>
    ${ok && !isNext(s) ? '<button class="primary" id="pin-stop">Use this station</button><small>Keeps earlier stops, then recalculates the rest of your trip.</small>' : ''}
    <button class="secondary" id="see-point">Show on map</button><button class="text-link" id="more-details">Station details</button></div>`,
    );
    dlg.scrollTop = 0;
    if ($('#pin-stop'))
      $('#pin-stop').onclick = () => {
        reroute([...prefix(), s.id]);
      };
    $('#see-point').onclick = () => {
      dlg.close();
      view.focus(s, 9);
    };
    $('#more-details').onclick = () =>
      stationDetails(state.stations.find((x) => x.id === s.id) || { ...s, type: 'public', address: '' });
  }

  root.innerHTML = `<div class="row"><h3>Battery reach</h3><button class="text-link" id="range-toggle" aria-pressed="true">Hide range</button></div>
    ${
      stops.length
        ? `<label class="reach-select">Check from<select id="check-from"><option value="0">Start · ${esc(d.from.name)} (${d.level}%)</option>
    ${stops.map((s, i) => `<option value="${i + 1}">After stop ${i + 1} · ${esc(s.stationName)} (100%)</option>`).join('')}</select></label>`
        : ''
    }
    <div id="range-info"></div><div id="route-options" aria-live="polite"></div>
    ${d.pins?.length ? '<button class="secondary full" id="automatic">Return to automatic route</button>' : ''}`;
  if ($('#automatic')) $('#automatic').onclick = () => reroute([]);
  if ($('#check-from')) $('#check-from').onchange = (e) => load(+e.target.value);
  let segment,
    enabled = true;
  const paint = () => view.reach(enabled ? segment : null);
  $('#range-toggle').onclick = (e) => {
    enabled = !enabled;
    paint();
    e.currentTarget.setAttribute('aria-pressed', String(enabled));
    e.currentTarget.textContent = enabled ? 'Hide range' : 'Show range';
  };
  async function load(i) {
    index = i;
    const token = ++serial,
      start = i ? stops[i - 1] : d.from,
      pct = i ? 100 : d.level;
    const budget = range(v, Math.max(0, pct - (d.reserve || 0)));
    const legs = r.legs.slice(
      i === 0 ? 0 : r.legs.findIndex((l) => l.destinationNodeId === 'CHARGER_' + start.stationId) + 1,
    );
    const info = $('#range-info'),
      options = $('#route-options');
    function updateRange() {
      segment = rangePath(legs, budget, (a, b) => view.map.distance(a, b));
      paint();
      info.innerHTML = `<b>${num(budget, 2)} km</b> usable range · ${d.reserve || 0}% reserve
      <small>Teal line from ${esc(source())} without another charge. ${!legs.length ? '' : segment.limit ? 'Dashed marker shows the estimated limit.' : 'Destination within range on this path.'}</small>`;
    }
    updateRange();
    rows = [];
    view.lastStop(null);
    overlay();
    options.innerHTML = '<small>Checking public chargers along the route…</small>';
    try {
      if (!cache.has(i)) {
        const trip = {
          ...tripBody(d, prefix()),
          startLatitude: start.latitude,
          startLongitude: start.longitude,
          currentEnergyPercentage: pct,
        };
        const coordinates = legs.flatMap((l) => l.geometry.map((p) => [p.longitude, p.latitude]));
        cache.set(
          i,
          api('routes/chargers', {
            method: 'POST',
            body: { trip, coordinates },
            signal: pending.signal,
          }),
        );
      }
      const data = await cache.get(i);
      if (pending.signal.aborted || token !== serial) return;
      if (data.fallbackGeometry.length) {
        legs.push({
          distanceKm: data.fallbackKm,
          geometry: data.fallbackGeometry.map(([longitude, latitude]) => ({ longitude, latitude })),
        });
        updateRange();
      }
      rows = data.stations.map((s) => ({
        ...s,
        last: s.id === data.lastId,
        tone:
          s.id === data.lastId
            ? 'last'
            : s.reach === 'IN'
              ? 'in'
              : s.reach === 'UNKNOWN'
                ? 'unknown'
                : 'out',
      }));
      overlay();
      const last = rows.find((s) => s.last);
      view.lastStop(data.lastId);
      const row = (
        s,
        flag = false,
      ) => `<button class="option-row ${flag ? 'farthest' : ''}" data-option="${s.id}">
        <i class="key ${s.tone}"></i><span><b>${esc(s.name)}</b>
        <small>${s.roadKm == null ? '' : num(s.roadKm) + ' km · '}${title(s)}${planned(s) >= 0 ? ' · Stop ' + (planned(s) + 1) : ''}</small>
        ${s.arrivalPercent != null ? `<small>Arrival ${num(s.arrivalPercent)}% · ${num(s.arrivalKwh, 2)} kWh</small>` : ''}</span>
        ${icon('chevron-right', 16)}</button>`;
      options.innerHTML = `${data.fallbackKm != null ? '<small>Direct-road reference only. The full trip is unconfirmed.</small>' : ''}
        ${last ? row(last, true) : '<small>No reachable charger confirmed within this search.</small>'}
        <div class="reach-legend"><span><i class="key in"></i>Reachable</span><span><i class="key out"></i>Outside limits</span><span><i class="key other"></i>Other</span></div>
        <details class="options-list"><summary>Route chargers (${rows.length})</summary>
        <small>Public stations within ${d.radius} km. Road estimates start at ${esc(source())} with no intervening charge. Numbered pins show planned stops.</small>
        ${rows.map((s) => row(s)).join('')}</details>
        ${data.incomplete ? '<small>Some road estimates are unavailable. Last reachable is provisional.</small><button id="retry-scan" class="text-link">Retry estimates</button>' : ''}`;
      all('[data-option]', options).forEach(
        (b) => (b.onclick = () => details(rows.find((s) => s.id === +b.dataset.option))),
      );
    } catch (err) {
      if (pending.signal.aborted || token !== serial) return;
      options.innerHTML = `<small>${esc(err.message)}</small><button class="text-link" id="retry-scan">Retry estimates</button>`;
    }
    const retry = $('#retry-scan', options);
    if (retry)
      retry.onclick = () => {
        cache.delete(i);
        load(i);
      };
  }
  load(0);
  return {
    checkLeg(n) {
      const i =
        n <= 0 ? 0 : stops.findIndex((s) => r.legs[n]?.sourceNodeId === 'CHARGER_' + s.stationId) + 1;
      if (i !== index && $('#check-from')) {
        $('#check-from').value = String(i);
        load(i);
      }
    },
    open(s) {
      const match = rows.find((x) => x.id === (s.id ?? s.stationId));
      if (match) details(match);
      else
        stationDetails(
          state.stations.find((x) => x.id === (s.id ?? s.stationId)) || {
            ...s,
            id: s.stationId,
            name: s.stationName,
            type: 'public',
            address: '',
          },
        );
    },
    dispose() {
      pending.abort();
      view.reach(null);
    },
  };
}