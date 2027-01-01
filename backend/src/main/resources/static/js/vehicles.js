import {
  $,
  all,
  api,
  esc,
  btn,
  icon,
  state,
  loadVehicles,
  chooseVehicle,
  current,
  modal,
  toast,
  range,
  ev,
  num,
  spec,
  car,
  alertBox,
  go,
  repaint,
  pageHeader,
  empty,
} from './core.js';

export function editVehicle(v = null, done = repaint) {
  const dlg = modal(
    v ? 'Edit vehicle' : 'Add vehicle',
    `
 <form id="car-form" class="stack">
  <label>Vehicle name<input name="name" placeholder="e.g. MG ZS EV" required maxlength="255" value="${esc(v?.name)}" autofocus></label>
  <div class="segmented" aria-label="Vehicle type">
   <label><input type="radio" name="type" value="EV" ${ev(v) ? 'checked' : ''}>${icon('zap')}Electric</label>
   <label><input type="radio" name="type" value="PETROL" ${!ev(v) ? 'checked' : ''}>${icon('fuel')}Petrol</label>
  </div>
  <fieldset id="electric" class="stack">
   <label>Usable battery (kWh)<input type="number" step=".01" min=".01" required name="batteryCapacityKwh" value="${esc(v?.batteryCapacityKwh)}" placeholder="69.90"></label>
   <label>Consumption (kWh/km)<input type="number" step=".001" min=".001" required name="energyConsumptionKwhPerKm" value="${esc(v?.energyConsumptionKwhPerKm)}" placeholder="0.177"></label>
   <small>For 17.7 kWh per 100 km, enter 0.177 kWh/km.</small>
  </fieldset>
  <fieldset id="petrol" class="stack">
   <label>Fuel tank (litres)<input type="number" step=".01" min=".01" required name="fuelTankCapacityLitres" value="${esc(v?.fuelTankCapacityLitres)}" placeholder="50"></label>
   <label>Fuel economy (km/L)<input type="number" step=".01" min=".01" required name="fuelConsumptionKmPerLitre" value="${esc(v?.fuelConsumptionKmPerLitre)}" placeholder="12"></label>
   <label>Fuel grade<input name="fuelType" required maxlength="255" value="${esc(v?.fuelType ?? 'Petrol')}"></label>
   <small>Direct routes are supported. Petrol stops are coming soon.</small>
  </fieldset>
  <div id="save-error" role="alert"></div>
  <button class="primary" type="submit">${icon('check')}Save vehicle</button>
 </form>`,
  );
  const form = $('#car-form');
  function mode() {
    const isEV = form.elements.type.value === 'EV';
    $('#petrol').hidden = $('#petrol').disabled = isEV;
    $('#electric').hidden = $('#electric').disabled = !isEV;
  }
  form.onchange = mode;
  mode();
  form.onsubmit = async (e) => {
    e.preventDefault();
    const data = Object.fromEntries(new FormData(form));
    for (const k of Object.keys(data))
      data[k] = ['type', 'name', 'fuelType'].includes(k) ? data[k].trim() : Number(data[k]);
    const send = $('button[type=submit]', form);
    send.disabled = true;
    try {
      const saved = await api(v ? 'vehicle/' + v.id : 'vehicle', {
        method: v ? 'PUT' : 'POST',
        body: data,
      });
      state.vehicles = state.vehicles
        .filter((i) => i.id !== saved.id)
        .concat(saved)
        .sort((a, b) => a.id - b.id);
      state.vehicleError = false;
      chooseVehicle(saved.id);
      dlg.close();
      toast('Vehicle saved');
      done();
    } catch (err) {
      $('#save-error', form).innerHTML = alertBox(err.message);
    } finally {
      send.disabled = false;
    }
  };
}
export const vehicleBox = (v) =>
  `${car}<span class="v-name"><strong>${esc(v?.name || (state.vehicles.length ? 'Select vehicle' : 'Add your first vehicle'))}</strong><small>${v ? spec(v) : state.vehicles.length ? 'Choose a vehicle from your list' : 'Enter your vehicle specifications'}</small></span>`;
export function selectVehicle(done) {
  const dlg = modal(
    'Select vehicle',
    `<div class="stack">${state.vehicles.map((v) => `<button data-id="${v.id}" class="vehicle-choice ${current() === v ? 'selected' : ''}">${vehicleBox(v)}${current() === v ? icon('circle-check') : ''}</button>`).join('')}
 <button class="secondary" id="create">${icon('plus')}Add vehicle</button></div>`,
  );
  all('[data-id]', dlg).forEach(
    (b) =>
      (b.onclick = () => {
        chooseVehicle(+b.dataset.id);
        dlg.close();
        done();
      }),
  );
  $('#create').onclick = () => editVehicle(null, done);
}
function removeVehicle(v) {
  const dlg = modal(
    'Delete vehicle?',
    `<p>This removes <b>${esc(v.name)}</b> from the shared vehicle database. This action cannot be undone.</p>
 <div class="actions"><button class="secondary" id="cancel">Cancel</button><button class="danger" id="delete">Delete vehicle</button></div>`,
  );
  $('#cancel').onclick = () => dlg.close();
  $('#delete').onclick = async (e) => {
    e.currentTarget.disabled = true;
    try {
      await api('vehicle/' + v.id, { method: 'DELETE' });
      if (current()?.id === v.id) state.result = null;
      await loadVehicles();
      dlg.close();
      toast('Vehicle deleted');
      repaint();
    } catch (err) {
      toast(err.message);
      dlg.close();
    }
  };
}
export function garage(el) {
  el.innerHTML = `<section class="page">${pageHeader('Vehicles', 'Manage the shared vehicle list for this SmartRoute server.', `<button class="primary" id="add">${icon('plus')}Add vehicle</button>`)}
 ${state.vehicleError ? alertBox('Vehicle list unavailable. Refresh to try again.') : ''}
 <div class="cards">${state.vehicles
   .map(
     (v) => `<article class="card vehicle-card">
 <div class="row"><span class="tag ${ev(v) ? 'mint' : ''}">${icon(ev(v) ? 'zap' : 'fuel', 15)}${ev(v) ? 'Electric' : 'Petrol'}</span>
 <div class="actions">${btn('edit' + v.id, 'pencil', 'Edit vehicle')}${btn('remove' + v.id, 'trash-2', 'Delete vehicle')}</div></div>
 <div class="car-hero">${car}</div>
 <h2>${esc(v.name)}</h2>
 <div class="stats">
  <span>${ev(v) ? 'Battery' : 'Tank'}<b>${ev(v) ? num(v.batteryCapacityKwh, 2) + ' kWh' : num(v.fuelTankCapacityLitres, 2) + ' L'}</b></span>
  <span>${ev(v) ? 'Consumption' : 'Economy'}<b>${ev(v) ? num(v.energyConsumptionKwhPerKm, 3) + ' kWh/km' : num(v.fuelConsumptionKmPerLitre, 2) + ' km/L'}</b></span>
  <span>Full range<b>~${num(range(v), 0)} km</b></span>
 </div>
 <div class="actions"><button class="secondary" id="use${v.id}">Plan a trip ${icon('arrow-right', 16)}</button>${btn('calc' + v.id, 'calculator', 'Estimate energy for a distance', 'outlined')}</div>
 </article>`,
   )
   .join('')}</div>
 ${!state.vehicles.length && !state.vehicleError ? empty('car-front', 'Your garage is empty', 'Add an EV or petrol vehicle to calculate a route.') : ''}
 <div class="page-links"><a href="#/energy">${icon('calculator')}Energy calculator</a><a href="#/guide">How estimates work ${icon('arrow-right', 16)}</a></div></section>`;
  $('#add').onclick = () => editVehicle();
  state.vehicles.forEach((v) => {
    $('#edit' + v.id).onclick = () => editVehicle(v);
    $('#remove' + v.id).onclick = () => removeVehicle(v);
    $('#use' + v.id).onclick = () => {
      chooseVehicle(v.id);
      go('planner');
    };
    $('#calc' + v.id).onclick = () => {
      chooseVehicle(v.id);
      go('energy');
    };
  });
}
export function energy(el) {
  const v = current();
  el.innerHTML = `<section class="page narrow">${pageHeader('Energy calculator', 'Check a known distance without looking up a road route.')}
 <form class="card stack" id="estimate">
 <button class="vehicle-choice" type="button" id="change-car">${vehicleBox(v)}${icon(v ? 'chevron-down' : 'plus')}</button>
 <label>Current ${ev(v) ? 'battery' : 'fuel'} (%)<input type="number" name="percent" required min="0" max="100" value="${state.draft.level}"></label>
 <label>Trip distance (km)<input type="number" name="km" required min=".001" step="any" placeholder="150"></label>
 <button type="submit" class="primary" ${v ? '' : 'disabled'}>${icon('calculator')}Calculate</button>
 <div id="estimate-result" aria-live="polite"></div></form></section>`;
  const form = $('#estimate');
  $('#change-car').onclick = () => (state.vehicles.length ? selectVehicle(repaint) : editVehicle());
  form.oninput = () => {
    $('#estimate-result', form).textContent = '';
  };
  form.onsubmit = async (e) => {
    e.preventDefault();
    const out = $('#estimate-result', form);
    const send = $('[type=submit]', form);
    send.disabled = true;
    const values = new FormData(form);
    try {
      const r = await api('energy/calculate', {
        method: 'POST',
        body: {
          vehicleId: v.id,
          currentEnergyPercentage: +values.get('percent'),
          distanceKm: +values.get('km'),
        },
      });
      if (
        form.elements.km.value !== values.get('km') ||
        form.elements.percent.value !== values.get('percent')
      )
        return;
      out.innerHTML =
        alertBox(
          r.journeyPossible
            ? 'Within your estimated range. No reserve included.'
            : 'More energy is needed for this distance.',
          r.journeyPossible ? 'ok' : 'warn',
        ) +
        `<div class="stats"><span>Available<b>${num(r.availableEnergy, 2)} ${esc(r.energyUnit)}</b></span><span>Required<b>${num(r.requiredEnergy, 2)} ${esc(r.energyUnit)}</b></span><span>Range<b>${num(r.reachableDistanceKm, 2)} km</b></span></div>`;
    } catch (err) {
      out.innerHTML = alertBox(err.message);
    } finally {
      send.disabled = false;
    }
  };
}
