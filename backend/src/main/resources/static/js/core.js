// Shared UI, storage and HTTP primitives. API data is escaped at the HTML boundary.
export const $ = (s, root = document) => root.querySelector(s);
export const all = (s, root = document) => Array.from(root.querySelectorAll(s));
export const esc = (v) =>
  String(v ?? '').replace(
    /[&<>"']/g,
    (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c],
  );
export const icon = (name, size = 19) =>
  `<svg aria-hidden="true" class="icon" width="${size}" height="${size}"><use href="assets/icons.svg#${name}"></use></svg>`;
export const btn = (id, symbol, title, cl = '') =>
  `<button type="button" id="${id}" aria-label="${title}" title="${title}" class="icon-btn ${cl}">${icon(symbol)}</button>`;
export const num = (x, d = 1) =>
  x == null || !Number.isFinite(+x) ? '—' : (+x).toLocaleString('en-US', { maximumFractionDigits: d });
export const duration = (m) => {
  let v = Math.round(m);
  return v < 1 ? 'Under 1 min' : (v >= 60 ? Math.floor(v / 60) + ' hr ' : '') + (v % 60) + ' min';
};
export const ev = (v) => v?.type !== 'PETROL';
export const current = () => state.vehicles.find((v) => v.id === state.draft.vehicleId);
export const range = (v, p = 100) =>
  v
    ? ((ev(v)
        ? v.batteryCapacityKwh / v.energyConsumptionKwhPerKm
        : v.fuelTankCapacityLitres * v.fuelConsumptionKmPerLitre) *
        p) /
      100
    : 0;
export const spec = (v) =>
  ev(v)
    ? num(v.batteryCapacityKwh, 2) + ' kWh · Electric'
    : num(v.fuelTankCapacityLitres, 2) + ' L · Petrol';
export const car = '<img class="car" src="assets/car.svg" alt="">';
export const motion = () => !matchMedia('(prefers-reduced-motion: reduce)').matches;
export const mobile = () => matchMedia('(max-width: 760px)').matches;
export const point = (p) => [p.latitude, p.longitude];
export const coords = (p) => p.latitude.toFixed(5) + ', ' + p.longitude.toFixed(5);
export const validPoint = (p) =>
  p &&
  Number.isFinite(p.latitude) &&
  Number.isFinite(p.longitude) &&
  Math.abs(p.latitude) <= 90 &&
  Math.abs(p.longitude) <= 180;
export const example = [
  { name: 'Sukkur, Sindh', latitude: 27.7052, longitude: 68.8574 },
  { name: 'Karachi, Sindh', latitude: 24.8607, longitude: 67.0011 },
];
export const defaults = () => ({
  from: example[0],
  to: example[1],
  vehicleId: null,
  level: 60,
  radius: 10,
});
export const state = {
  vehicles: [],
  stations: [],
  cities: [],
  draft: defaults(),
  result: null,
  showStations: true,
  street: false,
  vehicleError: false,
  stationError: false,
};
export function read(key, initial = null) {
  try {
    return JSON.parse(localStorage.getItem('sr.' + key)) ?? initial;
  } catch {
    return initial;
  }
}
export function write(key, v) {
  try {
    localStorage.setItem('sr.' + key, JSON.stringify(v));
    return true;
  } catch {
    return false;
  }
}
let timer;
export function toast(text) {
  const el = $('#toast');
  el.textContent = text;
  el.classList.add('shown');
  clearTimeout(timer);
  timer = setTimeout(() => el.classList.remove('shown'), 3400);
}
export function modal(title, contents) {
  const el = $('#dialog');
  el.setAttribute('aria-labelledby', 'modal-title');
  el.innerHTML = `<div class="row modal-head"><h2 id="modal-title">${esc(title)}</h2>${btn('dismiss', 'x', 'Close')}</div>${contents}`;
  $('#dismiss').onclick = () => el.close();
  el.onclick = (e) => {
    if (e.target === el) {
      let r = el.getBoundingClientRect();
      if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom)
        el.close();
    }
  };
  if (!el.open) el.showModal();
  return el;
}
export function alertBox(text, kind = 'warn') {
  return `<div class="notice ${kind}" role="status">${icon(kind === 'warn' ? 'circle-alert' : 'info', 17)}<span>${esc(text)}</span></div>`;
}
export async function api(path, { method = 'GET', body, signal } = {}) {
  const timeout = AbortSignal.timeout(path.includes('routes/') ? 120000 : 20000);
  let res;
  try {
    res = await fetch('api/' + path, {
      method,
      headers: body ? { 'Content-Type': 'application/json' } : {},
      body: body ? JSON.stringify(body) : undefined,
      signal: signal ? AbortSignal.any([signal, timeout]) : timeout,
    });
  } catch (err) {
    if (signal?.aborted) throw err;
    throw new Error(
      timeout.aborted
        ? 'The server took too long. Please retry.'
        : 'Could not reach SmartRoute. Check the server and try again.',
    );
  }
  if (res.status === 204) return null;
  let json = await res.json().catch(() => null);
  if (!res.ok) throw new Error(json?.message || `Request failed (${res.status}). Please try again.`);
  if (json === null) throw new Error('The server returned an empty response.');
  return json;
}
export async function loadVehicles() {
  try {
    state.vehicles = await api('vehicle');
    state.vehicleError = false;
    if (!current())
      state.draft.vehicleId =
        state.vehicles.find((v) => v.id === read('vehicle'))?.id ??
        state.vehicles.find(ev)?.id ??
        state.vehicles[0]?.id ??
        null;
  } catch {
    state.vehicleError = true;
  }
}
export async function loadStations() {
  try {
    state.stations = (await api('stations')).filter(validPoint);
    state.stationError = false;
  } catch {
    state.stationError = true;
  }
}
export function chooseVehicle(id) {
  if (state.draft.vehicleId !== id) state.draft.pins = [];
  state.draft.vehicleId = id;
  write('vehicle', id);
  state.result = null;
}
export function geolocate() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation)
      return reject(
        new Error('Location access needs localhost or HTTPS. Pick a point on the map instead.'),
      );
    navigator.geolocation.getCurrentPosition(
      (p) =>
        resolve({
          name: 'Current location',
          latitude: p.coords.latitude,
          longitude: p.coords.longitude,
        }),
      (e) =>
        reject(
          new Error(
            e.code === 1
              ? 'Location permission denied. Choose a city or a point on the map.'
              : 'Location unavailable. Enter a city or choose a map point.',
          ),
        ),
      { enableHighAccuracy: true, timeout: 12000, maximumAge: 60000 },
    );
  });
}
export function go(page) {
  if (location.hash === '#/' + page) repaint();
  else location.hash = '/' + page;
}
export const repaint = () => window.dispatchEvent(new Event('render'));
export const saved = () => {
  let trips = read('trips', []);
  return Array.isArray(trips)
    ? trips.filter(
        (t) =>
          t?.draft &&
          validPoint(t.draft.from) &&
          validPoint(t.draft.to) &&
          typeof t.draft.from.name === 'string' &&
          typeof t.draft.to.name === 'string' &&
          Number.isSafeInteger(t.id) &&
          t.id > 0,
      )
    : [];
};
export function saveTrip() {
  const trips = saved(),
    draft = state.draft;
  const entry = { id: Date.now(), draft, vehicleName: current().name };
  if (
    !write('trips', [entry, ...trips.filter((t) => JSON.stringify(t.draft) !== JSON.stringify(draft))])
  )
    return toast('This browser could not save your trip.');
  toast('Saved to this browser');
}
export const pageHeader = (title, desc, action = '') =>
  `<div class="page-title"><div><h1>${title}</h1><p>${desc}</p></div>${action}</div>`;
export const empty = (symbol, title, text, cta = '') =>
  `<div class="empty"><div class="badge-icon">${icon(symbol, 28)}</div><h2>${title}</h2><p>${text}</p>${cta}</div>`;