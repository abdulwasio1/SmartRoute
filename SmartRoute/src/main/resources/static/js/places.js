import { $, all, icon, esc, modal, validPoint, coords, geolocate, alertBox, state } from './core.js';

// Only explicit address searches leave the browser. Local suggestions use no remote service.
let lastSearch = 0;
const cache = new Map();
const provider = 'https://nominatim.openstreetmap.org/search';
async function addresses(query) {
  if (cache.has(query)) return cache.get(query);
  if (Date.now() - lastSearch < 1100) throw new Error('Wait a moment before searching again.');
  lastSearch = Date.now();
  const params = new URLSearchParams({
    q: query,
    countrycodes: 'pk',
    format: 'jsonv2',
    limit: '6',
    'accept-language': 'en',
  });
  const res = await fetch(provider + '?' + params, { signal: AbortSignal.timeout(12000) });
  if (!res.ok) throw new Error('Address search unavailable. Choose a city or use the map.');
  const list = (await res.json())
    .map((p) => ({ name: p.display_name, latitude: +p.lat, longitude: +p.lon }))
    .filter(validPoint);
  cache.set(query, list);
  return list;
}
const match = (value, q) => value.toLowerCase().includes(q);
export function choosePoint(which, done, pick) {
  const dlg = modal(
    which === 'from' ? 'Starting point' : 'Destination',
    `<form id="place-search" class="search-line">
 ${icon('search')}<input aria-label="City, address or coordinates" autofocus autocomplete="off" placeholder="City, station, or latitude, longitude" maxlength="200" id="query"><button type="submit" class="small-blue" title="Search addresses" aria-label="Search addresses">${icon('arrow-right', 17)}</button></form>
 <div class="quick"><button id="gps">${icon('locate-fixed', 16)}Current location</button><button id="pick">${icon('map-pin', 16)}Pick on map</button></div>
 <div id="places" class="places"></div>
 <small>Press Enter to search addresses in Pakistan via <a target="_blank" rel="noopener" href="https://www.openstreetmap.org/copyright">© OpenStreetMap contributors</a>.</small>`,
  );
  const input = $('#query'),
    places = $('#places');
  let version = 0;
  function select(p) {
    dlg.close();
    done(p, which);
  }
  function list(rows, title) {
    places.innerHTML =
      `<div class="eyebrow">${title}</div>` +
      rows
        .map(
          (p, i) =>
            `<button data-place="${i}">${icon(p.station ? 'zap' : 'map-pin', 18)}<span>${esc(p.name)}<small>${esc(p.sub || coords(p))}</small></span></button>`,
        )
        .join('');
    all('button', places).forEach((b) => (b.onclick = () => select(rows[+b.dataset.place])));
  }
  function local() {
    version++;
    const q = input.value.trim().toLowerCase();
    if (!q) {
      list(
        state.cities.slice(0, 5).map(([city, latitude, longitude, , province]) => ({
          name: city + ', ' + province,
          latitude,
          longitude,
        })),
        'Popular cities',
      );
      return;
    }
    if (/^[-+.\d\s,]+$/.test(q)) {
      const nums = q
        .split(/[\s,]+/)
        .filter(Boolean)
        .map(Number);
      const p = { latitude: nums[0], longitude: nums[1] };
      if (nums.length === 2 && validPoint(p)) {
        p.name = coords(p);
        list([p], 'Coordinates');
        return p;
      }
      places.innerHTML = alertBox('Enter latitude and longitude, e.g. 27.7052, 68.8574.');
      return;
    }
    const cities = state.cities
      .filter((c) => match(c[0] + ', ' + c[4], q))
      .sort((a, b) => a[0].toLowerCase().indexOf(q) - b[0].toLowerCase().indexOf(q))
      .slice(0, 5)
      .map(([city, latitude, longitude, , province]) => ({
        name: city + ', ' + province,
        latitude,
        longitude,
      }));
    const stations = state.stations
      .filter((s) => match(s.name + ' ' + s.city, q))
      .slice(0, 3)
      .map((s) => ({
        name: s.name,
        sub: 'Charging station · ' + s.city,
        station: true,
        latitude: s.latitude,
        longitude: s.longitude,
      }));
    list(
      [...cities, ...stations],
      cities.length + stations.length ? 'Matches in Pakistan' : 'No local matches',
    );
    const search = document.createElement('button');
    search.innerHTML = icon('search') + 'Search addresses for “' + esc(q) + '”';
    search.onclick = remote;
    places.append(search);
  }
  async function remote() {
    const q = input.value.trim();
    if (!q) return;
    if (/^[-+.\d\s,]+$/.test(q)) {
      const p = local();
      if (p) select(p);
      return;
    }
    const id = ++version;
    places.textContent = 'Searching…';
    try {
      const rows = await addresses(q);
      if (id === version)
        list(rows, rows.length ? 'Address results' : 'No results. Try another name or pick on map.');
    } catch {
      if (id === version)
        places.innerHTML = alertBox(
          'Could not search addresses. Pick a point on the map or use coordinates.',
        );
    }
  }
  input.oninput = local;
  local();
  $('#place-search').onsubmit = (e) => {
    e.preventDefault();
    remote();
  };
  $('#pick').onclick = () => {
    dlg.close();
    pick(which);
  };
  $('#gps').onclick = async (e) => {
    const button = e.currentTarget;
    button.disabled = true;
    button.textContent = 'Locating…';
    try {
      const p = await geolocate();
      if (button.isConnected && dlg.open) select(p);
    } catch (e) {
      places.innerHTML = alertBox(e.message);
      button.disabled = false;
      button.textContent = 'Try again';
    }
  };
}
