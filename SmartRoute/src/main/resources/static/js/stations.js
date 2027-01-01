import {
  $,
  all,
  icon,
  btn,
  esc,
  modal,
  num,
  go,
  state,
  alertBox,
  point,
  loadStations,
  repaint,
  toast,
  geolocate,
  coords,
  api,
} from './core.js';
import { mapShell, mapView, power, stationStatus } from './map.js';

export function stationDetails(s) {
  const url = /^https?:\/\//i.test(s.sourceUrl || '') ? s.sourceUrl : null;
  const dlg = modal(
    'Station details',
    `<div class="stack">
 <div class="row"><span class="tag mint">${icon('zap', 15)} ${power(s)}</span><span class="tag">${esc(s.type)}</span></div>
 <div><h2>${esc(s.name)}</h2><p>${esc(s.address)}, ${esc(s.city)}</p></div>
 <dl>${[
   ['Availability', stationStatus(s)],
   ['Charging speed', s.speed || 'Unlisted'],
   ['Operator', s.operator || 'Unlisted'],
   ['Coordinates', coords(s)],
   ['Source', s.source || 'Local directory'],
 ]
   .map(([k, v]) => `<div><dt>${k}</dt><dd>${esc(v)}</dd></div>`)
   .join('')}<div id="availability"><dt>Loading station details…</dt></div></dl>
 ${alertBox('Check access, connector compatibility and availability with the operator before travelling.', 'info')}
 <button id="use-station" class="primary">${icon('flag')}Set as destination</button>
 ${url ? `<a class="text-link" href="${esc(url)}" target="_blank" rel="noopener noreferrer">View source ${icon('external-link', 16)}</a>` : ''}
 </div>`,
  );
  const extra = $('#availability', dlg);
  api('stations/' + s.id + '/details')
    .then((d) => {
      const price =
        s.price == null
          ? 'Unlisted'
          : [num(s.price, 2), d.currency, d.per ? 'per ' + d.per : ''].filter(Boolean).join(' ');
      const rows = [
        ['Hours', d.open24h ? 'Open 24 hours' : d.hours || 'Unlisted'],
        ['Connectors', d.connectors.join(', ') || 'Unlisted'],
        ['Payments', d.payments.join(', ') || 'Unlisted'],
        ['Price', price],
      ];
      if (d.lastSyncedAt) rows.push(['Last sync', d.lastSyncedAt.slice(0, 10)]);
      extra.outerHTML = rows
        .map(([key, value]) => `<div><dt>${key}</dt><dd>${esc(value)}</dd></div>`)
        .join('');
    })
    .catch(() => {
      extra.textContent = 'Extra station details unavailable.';
    });
  $('#use-station').onclick = () => {
    state.draft.pins = [];
    state.draft.to = { name: s.name, latitude: s.latitude, longitude: s.longitude };
    state.result = null;
    dlg.close();
    go('planner');
  };
}

export function directory(el) {
  el.innerHTML = `<section class="map-page directory">${mapShell()}
 <aside class="panel">
 <div class="row"><h1>Charging stations</h1>${btn('refresh', 'refresh-cw', 'Reload stations')}</div>
 <div class="search-line">${icon('search')}<input type="search" id="keyword" aria-label="Search stations" placeholder="Search city, station or operator"></div>
 <div class="filters"><select id="access" aria-label="Access"><option value="">All access</option><option value="public">Public</option><option value="home">Home</option><option value="business">Business</option></select>
 <select id="power" aria-label="Minimum power"><option value="0">Any power</option><option value="50">50+ kW</option><option value="100">100+ kW</option><option value="150">150+ kW</option></select>
 <button id="near" class="secondary">${icon('locate-fixed', 16)} Near me</button></div>
 <div class="row"><small id="count" role="status"></small><button class="text-link" id="reset">Clear filters</button></div>
 <div id="station-list"></div></aside>
 </section>`;
  let alive = true,
    location = null;
  const view = mapView({ onStation: stationDetails });
  const list = $('#station-list'),
    input = $('#keyword'),
    powerSelect = $('#power'),
    access = $('#access'),
    near = $('#near');
  function distance(s) {
    return view.map.distance(point(location), point(s)) / 1000;
  }
  function filter() {
    const q = input.value.toLowerCase().trim(),
      kw = +powerSelect.value;
    const found = state.stations.filter(
      (s) =>
        (!q || [s.name, s.operator, s.city, s.address].join(' ').toLowerCase().includes(q)) &&
        (!kw || s.powerKw >= kw) &&
        (!access.value || s.type?.toLowerCase() === access.value),
    );
    if (location) found.sort((a, b) => distance(a) - distance(b));
    else found.sort((a, b) => a.city.localeCompare(b.city) || a.name.localeCompare(b.name));
    view.stations(found);
    view.setBounds(location ? [point(location), ...found.slice(0, 4).map(point)] : found.map(point));
    near.classList.toggle('active', !!location);
    $('#count').textContent = found.length + ' stations' + (location ? ' · nearest first' : '');
    list.innerHTML = found
      .map(
        (s, i) => `<article class="station-row">
   <button class="loc" data-show="${i}" title="Show on map">${icon('zap', 18)}
    <span class="v-name"><strong>${esc(s.name)}</strong><small>${esc(s.city)} · ${power(s)}${location ? ' · ' + num(distance(s)) + ' km away' : ''}</small></span>
   </button><button class="icon-btn" data-detail="${i}" aria-label="Details for ${esc(s.name)}">${icon('chevron-right')}</button></article>`,
      )
      .join('');
    list.scrollTop = 0;
    if (!found.length)
      list.innerHTML = state.stationError
        ? alertBox('Directory unavailable. Use reload to retry.')
        : alertBox(
            state.stations.length
              ? 'No matches. Try a different city or power level.'
              : 'No stations are stored yet. The server owner can sync the PakEV directory.',
            'info',
          );
    all('[data-show]', list).forEach(
      (b) =>
        (b.onclick = () => {
          all('.station-row', list).forEach((e) => e.classList.remove('selected'));
          b.parentElement.classList.add('selected');
          view.focus(found[+b.dataset.show]);
          toast('Showing ' + found[+b.dataset.show].name);
        }),
    );
    all('[data-detail]', list).forEach(
      (b) => (b.onclick = () => stationDetails(found[+b.dataset.detail])),
    );
  }
  input.oninput = powerSelect.onchange = access.onchange = filter;
  near.onclick = async () => {
    if (location) {
      location = null;
      filter();
      return;
    }
    near.disabled = true;
    try {
      location = await geolocate();
      if (alive) filter();
    } catch (e) {
      toast(e.message);
    } finally {
      near.disabled = false;
    }
  };
  $('#reset').onclick = () => {
    input.value = access.value = '';
    powerSelect.value = 0;
    location = null;
    filter();
  };
  $('#refresh').onclick = async (e) => {
    e.currentTarget.disabled = true;
    await loadStations();
    if (alive) repaint();
  };
  filter();
  return () => {
    alive = false;
    view.dispose();
  };
}