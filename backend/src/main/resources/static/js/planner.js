import { chargerPlan, tripBody } from './charger-plan.js';
import {
  $,
  all,
  icon,
  btn,
  esc,
  modal,
  state,
  defaults,
  api,
  ev,
  current,
  range,
  num,
  duration,
  alertBox,
  saveTrip,
  toast,
  coords,
  geolocate,
  point,
  loadVehicles,
  mobile,
} from './core.js';
import { mapView, mapShell, roadPreview, stationStatus, power } from './map.js';
import { stationDetails } from './stations.js';
import { choosePoint } from './places.js';
import { selectVehicle, vehicleBox, editVehicle } from './vehicles.js';

function placeField(which, label) {
  const p = state.draft[which],
    from = which === 'from';
  return `<div class="place-field ${which}"><button type="button" class="place" id="${which}" title="${esc(p ? coords(p) : label)}">
 ${from ? '<span class="origin-dot"></span>' : icon('map-pin', 21)}
 <span><small>${label}</small><b>${esc(p?.name || (from ? 'Choose start' : 'Choose destination'))}</b></span>
 </button>${from ? btn('use-gps', 'locate-fixed', 'Start from my location') : ''}</div>`;
}
function editor() {
  const v = current(),
    d = state.draft,
    isEV = ev(v);
  return `<div class="row title-row"><h1>Plan your trip</h1>${btn('reset', 'rotate-ccw', 'Clear trip', 'muted')}</div>
 <div class="places-pair">
 ${placeField('from', 'From')}${btn('swap', 'arrow-down-up', 'Swap locations', 'swap')}${placeField('to', 'To')}
 </div>
 <div class="vehicle-section">
 <div class="row"><h3>Vehicle</h3><a class="text-link" href="#/vehicles">Manage ${icon('chevron-right', 15)}</a></div>
 ${
   state.vehicleError
     ? `<button type="button" class="secondary full" id="retry-vehicles">${icon('refresh-cw')}Retry loading vehicles</button>`
     : `<button type="button" class="vehicle-choice" id="choose-car">${vehicleBox(v)}${icon(v ? 'chevron-down' : 'plus', 18)}</button>`
 }
 </div>
 <div class="level-section">
 <div class="row"><label for="level" class="field-title">${icon(isEV ? 'battery-charging' : 'fuel', 21)}${isEV ? 'Battery level' : 'Fuel level'}</label>
 <output class="value" id="level-val" for="level">${d.level}%</output></div>
 <input type="range" id="level" min="0" max="100" value="${d.level}">
 <div class="row range-info"><small id="range-text"></small><small>100%</small></div>
 </div>
 ${
   isEV
     ? `<div class="options">
 <div class="row"><span class="field-title">${icon('radius', 18)}Search radius ${btn('about-radius', 'info', 'About the station search radius', 'inline-icon')}</span>
 <div class="stepper">${btn('less', 'minus', 'Decrease radius')}<label><input id="radius" aria-label="Station radius in kilometres" type="number" min="1" max="30" step="1" value="${d.radius}"> km</label>${btn('more', 'plus', 'Increase radius')}</div></div>
 <div class="row"><label class="field-title" for="reserve">${icon('battery-charging', 18)}Arrival reserve</label>
 <select id="reserve">${[0, 5, 10, 15, 20, 25, 30].map((n) => '<option value="' + n + '" ' + (n === d.reserve ? 'selected' : '') + '>' + n + '%</option>').join('')}</select></div>
 ${d.pins?.length ? '<button id="clear-pins" class="text-link" type="button">Clear chosen stops (' + d.pins.length + ')</button>' : ''}
 <div class="row"><label for="priority" class="field-title">${icon('sliders-horizontal', 18)}Route priority</label>
 <select id="priority"><option value="fewest">Fewest stops</option><option value="shortest" ${d.shortest ? 'selected' : ''}>Shortest distance</option></select>
 </div></div>`
     : alertBox('Direct petrol routes are available. Fuel station suggestions are coming soon.', 'info')
 }
 <div id="plan-error" role="alert"></div>
 <div class="action-base"><button class="primary full plan" type="button" id="calculate">${icon('route', 21)}Calculate route ${icon('arrow-right', 19)}</button>
 <div id="busy" hidden><span class="spinner"></span>Finding a road route…<button class="text-link" id="cancel-route">Cancel</button></div></div>`;
}
function summary(r) {
  const d = state.draft,
    unit = r.energyUnit === 'kWh' ? 'kWh' : 'L',
    electric = unit === 'kWh',
    count = r.chargingStops.length;
  const hasRoad = r.totalDistanceKm != null;
  const title = r.journeyPossible ? 'Trip overview' : hasRoad ? 'More fuel needed' : 'No route found';
  const from = esc(d.from.name.split(',')[0]),
    to = esc(d.to.name.split(',')[0]);
  const coverage = r.selectionLimited
    ? `The planner considered ${r.selectedStations} of ${r.candidateStations} matching stations.`
    : `Stations considered: ${r.selectedStations} of ${r.candidateStations}.`;
  let error = r.journeyPossible
    ? ''
    : hasRoad
      ? 'You need approximately ' +
        num(r.totalConsumedEnergy, 2) +
        ' L for this road route. You have ' +
        num(r.initialEnergy, 2) +
        ' L. Fuel stops are coming soon.'
      : 'No feasible trip was found for these settings. Try a larger radius or a higher starting charge. ' +
        coverage;
  return `<div class="row title-row"><button class="text-link" id="edit-trip">${icon('arrow-left', 17)}Edit trip</button><div class="actions">${btn('print', 'printer', 'Print itinerary')}${btn('save', 'bookmark', 'Save trip on this browser')}</div></div>
 <div class="result-head"><h1>${title}</h1><p>${from} → ${to} · ${esc(r.vehicleName)}</p></div>
 ${error ? alertBox(error) : ''}
 ${
   hasRoad
     ? `<div class="trip-stats">
 <span>${icon('route')}<b>${num(r.totalDistanceKm)} km</b>Distance</span><span>${icon('clock')}<b>${esc(duration(r.drivingDurationMinutes))}</b>Driving time</span>
 <span>${icon(electric ? 'zap' : 'fuel')}<b>${electric ? count : num(r.totalConsumedEnergy, 2) + ' L'}</b>${electric ? (count === 1 ? 'Charge stop' : 'Charge stops') : 'Fuel needed'}</span></div>`
     : ''
 }
 ${
   r.journeyPossible
     ? `<div class="arrive"><span>${icon(electric ? 'battery-charging' : 'fuel')}Estimated arrival</span><strong>${num(r.remainingEnergy, 2)} ${unit}</strong></div>
 <small class="important">${electric && d.reserve ? d.reserve + '% reserve per leg.' : 'No safety reserve included.'}${count ? ' Driving time excludes charging.' : ''}</small>
 ${electric ? '<div id="charger-plan"></div>' : ''}
 <div class="row"><h3>Itinerary</h3><button id="whole" class="text-link">Full route</button></div>
 <div class="timeline">
 <div class="endpoint start"><strong>${from}</strong><small>Leave with ${num(r.initialEnergy, 2)} ${unit}</small></div>
 ${r.legs
   .map((l, i) => {
     const s = r.chargingStops.find((s) => 'CHARGER_' + s.stationId === l.destinationNodeId);
     return `<button data-leg="${i}" class="leg">${icon('car-front', 16)} ${num(l.distanceKm)} km · ${esc(duration(l.drivingDurationMinutes))} · ${num(l.consumedEnergy, 2)} ${unit} ${icon('chevron-right', 15)}</button>
 ${s ? `<button class="stop" data-station="${s.stationId}"><span class="stop-bullet">${r.chargingStops.indexOf(s) + 1}</span><strong>${esc(s.stationName)}</strong><small>${esc(s.city)} · ${power(s)} · ${esc(stationStatus(s))}</small><b>+${num(s.chargedEnergyKwh, 2)} kWh</b><small>${num(s.arrivalEnergyKwh, 2)} → ${num(s.departureEnergyKwh, 2)} kWh</small>${s.powerKw > 0 ? '<small>Ideal charge time · ' + duration((s.chargedEnergyKwh * 60) / s.powerKw) + ' at rated power</small>' : ''}</button>` : ''}`;
   })
   .join('')}
 <div class="endpoint end"><strong>${to}</strong><small>Arrive with ${num(r.remainingEnergy, 2)} ${unit}</small></div></div>`
     : ''
 }
 ${electric && !r.journeyPossible ? '<div id="charger-plan"></div>' : ''}
 <details class="notes"><summary>Estimates and limitations</summary>
 <dl><div><dt>Starting energy</dt><dd>${num(r.initialEnergy, 2)} ${unit}</dd></div>${hasRoad ? `<div><dt>Required</dt><dd>${num(r.totalConsumedEnergy, 2)} ${unit}</dd></div>` : ''}
 ${
   electric
     ? `<div><dt>Stations considered</dt><dd>${r.selectedStations} of ${r.candidateStations}</dd></div>
 <div><dt>Charging added</dt><dd>${num(r.totalReplenishedEnergy, 2)} kWh</dd></div>`
     : ''
 }</dl>
 <ul>${r.warnings.map((w) => '<li>' + esc(w) + '</li>').join('')}</ul></details>
 ${count ? alertBox('Verify charger access and connector compatibility before leaving. Each stop assumes a full charge.', 'info') : ''}
 ${!r.journeyPossible ? '<button id="adjust" class="primary full">Adjust trip</button>' : ''}`;
}

export function planner(el) {
  el.innerHTML = `<section class="map-page planner">${mapShell()}<aside class="panel" aria-label="Route planner">
 <button class="handle" id="handle" aria-label="Expand map" aria-expanded="true"></button>
 <div id="panel-body" class="stack"></div></aside></section>`;
  const section = $('.planner'),
    panel = $('#panel-body');
  let alive = true,
    version = 0,
    picking = null,
    request = null;
  let analysis;
  const view = mapView({
    onStation: (s) => (analysis ? analysis.open(s) : stationDetails(s)),
    onPick: pickPoint,
  });
  function collapse(hidden) {
    section.classList.toggle('collapsed', hidden);
    if (hidden) $('.panel').scrollTop = 0;
    $('#handle').setAttribute('aria-expanded', String(!hidden));
    $('#handle').setAttribute('aria-label', hidden ? 'Show planner' : 'Expand map');
  }
  function problem(message) {
    const error = $('#plan-error');
    error.innerHTML = alertBox(message);
    const sheet = $('.panel');
    sheet.scrollTop = sheet.scrollHeight;
  }
  function setPoint(p, which) {
    if (!alive || request) return;
    state.draft.pins = [];
    state.draft[which] = p.name ? p : { ...p, name: coords(p) };
    picking = null;
    state.result = null;
    section.classList.remove('collapsed', 'picking');
    render();
  }
  function pickPoint(p, which) {
    if (request || state.result) return;
    const key = which || picking;
    if (key) {
      setPoint(p, key);
      return;
    }
    const dlg = modal(
      'Use this map point?',
      `<div class="stack"><p>${coords(p)}</p><button id="as-from" class="secondary">Set as start</button><button id="as-to" class="primary">Set as destination</button></div>`,
    );
    for (const k of ['from', 'to'])
      $('#as-' + k).onclick = () => {
        dlg.close();
        setPoint(p, k);
      };
  }
  function pickMode(key) {
    picking = key;
    section.classList.toggle('picking', !!key);
    collapse(!!key && mobile());
    if (key) {
      view.notice.innerHTML = `<div class="pick-message">Tap the map to set ${key === 'from' ? 'your start' : 'the destination'} <button id="end-pick" class="text-link">Cancel</button></div>`;
      $('#end-pick').onclick = () => pickMode(null);
    } else layerSwitch();
  }
  function layerSwitch() {
    const enabled = state.showStations && !state.result;
    view.notice.innerHTML = `<button class="charger-switch" role="switch" aria-checked="${!!enabled}" id="show-chargers"><span>${icon('zap', 16)}</span>${state.result?.vehicleType === 'EV' ? 'Show other chargers' : 'Chargers'}<i></i></button>`;
    const toggle = $('#show-chargers');
    const update = (on) => {
      toggle.setAttribute('aria-checked', on);
      view.stations(
        on
          ? state.stations.filter(
              (s) =>
                s.type?.toLowerCase() === 'public' &&
                !state.result?.chargingStops.some((c) => c.stationId === s.id),
            )
          : [],
      );
      if (on && state.stationError) toast('Could not load chargers. Reload them in Stations.');
    };
    update(!!enabled);
    toggle.onclick = () => {
      const on = toggle.getAttribute('aria-checked') !== 'true';
      if (!state.result) state.showStations = on;
      update(on);
      if (on && !state.stations.length && !state.stationError)
        toast('No chargers in the directory yet.');
    };
  }
  function showLeg(index) {
    const l = state.result?.legs[index];
    all('.leg', panel).forEach((b, i) => b.classList.toggle('active', i === index));
    analysis?.checkLeg(index);
    view.highlight(l);
    if (mobile() && l) collapse(true);
  }
  async function reroute(pins) {
    if (request) return;
    const c = (request = new AbortController());
    const dlg = modal(
      'Recalculating trip',
      '<div class="stack"><p>Checking each road leg and battery reserve…</p><button class="secondary" id="cancel-new">Cancel</button></div>',
    );
    const cancel = () => {
      if (!dlg.open) c.abort();
    };
    dlg.addEventListener('close', cancel, { once: true });
    $('#cancel-new').onclick = () => dlg.close();
    try {
      const next = await api('routes/calculate', {
        method: 'POST',
        body: tripBody(state.draft, pins),
        signal: c.signal,
      });
      if (!alive || c.signal.aborted || !dlg.open) return;
      if (!next.journeyPossible)
        throw Error('No complete trip found with these settings. The previous plan is unchanged.');
      state.draft.pins = pins;
      state.result = next;
      dlg.close();
      render();
      toast(pins.length ? 'Trip updated with your chosen stop' : 'Automatic plan restored');
    } catch (e) {
      if (alive && !c.signal.aborted) modal('Trip unchanged', alertBox(e.message));
    } finally {
      dlg.removeEventListener('close', cancel);
      if (request === c) request = null;
    }
  }
  function render() {
    analysis?.dispose();
    analysis = null;
    if (!alive) return;
    const v = current(),
      d = state.draft,
      r = state.result,
      ticket = ++version;
    panel.innerHTML = r ? summary(r) : editor();
    $('.panel').scrollTop = 0;
    collapse(false);
    picking = null;
    section.classList.remove('picking');
    layerSwitch();
    view.draw(d.from, d.to, r, null, showLeg, (stop) => analysis?.open(stop));
    if (r) {
      if (r.vehicleType === 'EV') analysis = chargerPlan(view, r, reroute);
      $('#edit-trip').onclick = () => {
        state.result = null;
        render();
      };
      if ($('#adjust')) $('#adjust').onclick = $('#edit-trip').onclick;
      $('#save').onclick = saveTrip;
      $('#print').onclick = () => window.print();
      if ($('#whole')) $('#whole').onclick = () => showLeg(-1);
      all('[data-leg]', panel).forEach((b) => (b.onclick = () => showLeg(+b.dataset.leg)));
      all('[data-station]', panel).forEach(
        (b) =>
          (b.onclick = () => {
            const s = state.stations.find((s) => s.id === +b.dataset.station);
            if (s) stationDetails(s);
            else view.focus(r.chargingStops.find((s) => s.stationId === +b.dataset.station));
          }),
      );
      return;
    }
    roadPreview().then((preview) => {
      if (alive && preview && version === ticket) view.draw(d.from, d.to, null, preview, showLeg);
    });
    for (const key of ['from', 'to']) $('#' + key).onclick = () => choosePoint(key, setPoint, pickMode);
    $('#use-gps').onclick = async (e) => {
      const b = e.currentTarget;
      b.disabled = true;
      try {
        const p = await geolocate();
        if (version === ticket) setPoint(p, 'from');
      } catch (err) {
        toast(err.message);
      } finally {
        b.disabled = false;
      }
    };
    $('#reset').onclick = () => {
      state.draft = { ...defaults(), from: null, to: null, vehicleId: d.vehicleId };
      pickMode(null);
      render();
    };
    $('#swap').onclick = () => {
      d.pins = [];
      [d.from, d.to] = [d.to, d.from];
      render();
    };
    if ($('#choose-car'))
      $('#choose-car').onclick = () =>
        state.vehicles.length ? selectVehicle(render) : editVehicle(null, render);
    if ($('#retry-vehicles'))
      $('#retry-vehicles').onclick = async () => {
        await loadVehicles();
        render();
      };
    const level = $('#level');
    function setLevel() {
      d.level = +level.value;
      level.style.setProperty('--fill', d.level + '%');
      $('#level-val').textContent = d.level + '%';
      $('#range-text').textContent = v
        ? 'Est. range ' + num(range(v, Math.max(0, d.level - (ev(v) ? d.reserve || 0 : 0))), 0) + ' km'
        : '0%';
    }
    level.oninput = setLevel;
    setLevel();
    if (ev(v)) {
      const field = $('#radius');
      function radius(val) {
        d.radius = Math.max(1, Math.min(30, Math.round(+val || 1)));
        field.value = d.radius;
        $('#less').disabled = d.radius === 1;
        $('#more').disabled = d.radius === 30;
      }
      radius(d.radius);
      field.onchange = () => radius(field.value);
      $('#less').onclick = () => radius(d.radius - 1);
      $('#more').onclick = () => radius(d.radius + 1);
      $('#reserve').onchange = (e) => {
        d.reserve = +e.target.value;
        setLevel();
      };
      if ($('#clear-pins'))
        $('#clear-pins').onclick = () => {
          d.pins = [];
          render();
        };
      $('#priority').onchange = (e) => (d.shortest = e.target.value === 'shortest');
      $('#about-radius').onclick = () =>
        modal(
          'Station search radius',
          '<p>Choose 1–30 km on either side of the main road route. This is the geographic distance to the route. The drive to a charger can be longer.</p><p>The planner checks all eligible public stations in this area and uses road distances to check battery range.</p>',
        );
    }
    $('#calculate').onclick = async () => {
      if (picking) pickMode(null);
      if (!d.from || !d.to) {
        choosePoint(!d.from ? 'from' : 'to', setPoint, pickMode);
        return;
      }
      if (state.vehicleError) return toast('Reload the vehicle list first.');
      if (!v) {
        if (state.vehicles.length) selectVehicle(render);
        else editVehicle(null, render);
        return;
      }
      if (view.map.distance(point(d.from), point(d.to)) < 1) {
        problem('Choose two different locations.');
        return;
      }
      if (request) return;
      const controller = (request = new AbortController());
      $('#plan-error').innerHTML = '';
      $('#busy').hidden = false;
      $('#calculate').hidden = true;
      const controls = all('button,input,select', panel).filter(
        (b) => !b.disabled && b.id !== 'cancel-route',
      );
      controls.forEach((b) => (b.disabled = true));
      view.lock(true);
      $('#cancel-route').onclick = () => controller.abort();
      try {
        const response = await api('routes/calculate', {
          method: 'POST',
          signal: controller.signal,
          body: tripBody(d),
        });
        if (!alive || controller.signal.aborted) return;
        state.result = response;
        request = null;
        render();
      } catch (err) {
        if (alive && !controller.signal.aborted) problem(err.message);
      } finally {
        request = null;
        if (alive) view.lock(false);
        if (alive && $('#busy')) {
          $('#busy').hidden = true;
          $('#calculate').hidden = false;
          controls.forEach((b) => (b.disabled = false));
        }
      }
    };
  }
  $('#handle').onclick = () =>
    picking ? pickMode(null) : collapse(!section.classList.contains('collapsed'));
  render();
  return () => {
    alive = false;
    analysis?.dispose();
    request?.abort();
    view.dispose();
  };
}