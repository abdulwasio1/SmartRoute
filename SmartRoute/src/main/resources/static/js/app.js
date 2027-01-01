import {
  $,
  icon,
  btn,
  esc,
  state,
  read,
  write,
  toast,
  loadStations,
  loadVehicles,
  go,
  repaint,
  empty,
  saved,
  pageHeader,
  modal,
} from './core.js';
import { planner } from './planner.js';
import { directory } from './stations.js';
import { energy, garage } from './vehicles.js';

const links = [
  ['planner', 'route', 'Trip planner'],
  ['stations', 'zap', 'Stations'],
  ['vehicles', 'car-front', 'Vehicles'],
  ['saved', 'bookmark', 'Saved trips'],
];
const pages = {
  planner,
  stations: directory,
  vehicles: garage,
  saved: library,
  energy,
  guide: info,
  help: info,
  about: info,
};
const names = {
  ...Object.fromEntries(links.map(([k, , name]) => [k, name])),
  energy: 'Energy calculator',
  guide: 'How it works',
  help: 'Help',
  about: 'About',
};
function library(el) {
  const list = saved();
  el.innerHTML = `<section class="page">${pageHeader('Saved trips', 'Stored in this browser. Open a trip to calculate it again with current data.', `<a href="#/planner" class="primary">${icon('plus')}Plan a trip</a>`)}
 ${
   list.length
     ? `<div class="cards">${list
         .map(
           ({ draft: d, id, vehicleName }) => `
 <article class="card saved-card"><div class="row"><span class="tag">${icon('bookmark', 14)}${new Date(id).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' })}</span>${btn('remove' + id, 'trash-2', 'Delete saved trip')}</div>
 <div class="saved-route"><strong>${esc(d.from.name)}</strong><strong>${esc(d.to.name)}</strong></div>
 <p>${esc(vehicleName)} · ${esc(d.level)}%</p><button class="secondary full" id="open${id}">Open trip ${icon('arrow-right', 17)}</button></article>`,
         )
         .join('')}</div>`
     : empty(
         'bookmark',
         'No saved trips yet',
         'After calculating a route, use the bookmark icon to keep the locations and vehicle settings here.',
       )
 }</section>`;
  for (const t of list) {
    $('#open' + t.id).onclick = () => {
      const v = state.vehicles.find((c) => c.id === t.draft.vehicleId);
      state.draft = {
        ...t.draft,
        pins: Array.isArray(t.draft.pins) ? t.draft.pins.filter(Number.isSafeInteger) : [],
        reserve: [5, 10, 15, 20, 25, 30].includes(t.draft.reserve) ? t.draft.reserve : 0,
        level: Math.max(0, Math.min(100, +t.draft.level || 0)),
        radius: Math.max(1, Math.min(30, +t.draft.radius || 10)),
      };
      if (!v) {
        state.draft.vehicleId = null;
        toast('Select a vehicle for this trip.');
      }
      state.result = null;
      go('planner');
    };
    $('#remove' + t.id).onclick = () => {
      const d = modal(
        'Remove saved trip?',
        '<p>This clears the saved trip from this browser.</p><button class="danger full" id="confirm">Remove trip</button>',
      );
      $('#confirm').onclick = () => {
        if (
          write(
            'trips',
            list.filter((e) => e.id !== t.id),
          )
        ) {
          d.close();
          repaint();
        } else toast('Unable to change browser storage.');
      };
    };
  }
}
const faq = [
  [
    'Which charger can I reach last?',
    'Battery reach checks public chargers along your route by road. Orange marks the farthest reachable position along the route. It may differ from the numbered stops. Check from a planned stop to see the next full-charge range. Choose another charger to recalculate. Always confirm access and keep a margin.',
  ],
  [
    'How do I start from my current position?',
    'Tap the location icon in the From field. Allow location access in your browser. GPS needs localhost or HTTPS. You can also choose a city, type coordinates in latitude, longitude order, or pick a point on the map.',
  ],
  [
    'Why does the preview differ from my trip?',
    'The opening preview is a saved OSRM road route from Sukkur to Karachi. Calculate route checks your vehicle, current charge and road connections. Charging stops and updated map data can change the result.',
  ],
  [
    'What if no EV route is found?',
    'Try widening the station search radius or increasing your starting charge if you can charge before leaving. All eligible public chargers in the search area are considered. Other road corridors may have different options.',
  ],
  [
    'Can I trust charger availability?',
    'Unknown means that the directory does not confirm availability. Check access, payment, power, opening hours and connector compatibility with the operator.',
  ],
  [
    'What about petrol vehicles?',
    'Direct driving time, distance and fuel estimates are available. Petrol station recommendations are coming soon.',
  ],
  [
    'Who can see my vehicles and trips?',
    'Vehicles are shared across this server. There are no accounts yet. Saved trips stay in this browser, including any GPS coordinates you choose to save. Remove them on shared devices.',
  ],
  [
    'Why are there no vehicles or stations?',
    'Add your vehicle on the Vehicles page. For a new installation, the server owner can sync charging stations from PakEV using the instructions in the project README.',
  ],
  [
    'Why does a route request fail?',
    'Check the backend connection and try points on known drivable roads. A routing service outage or timeout may clear on retry. The regional map can still display while online directions are unavailable.',
  ],
];
function info(el, page) {
  const topic = page === 'guide' ? 'How it works' : page === 'help' ? 'Help centre' : 'About SmartRoute';
  const guide = [
    [
      'car-front',
      'Choose your vehicle',
      'Enter usable battery capacity and energy per kilometre for an EV, or tank capacity and kilometres per litre for petrol. Set the current level before planning.',
    ],
    [
      'map-pin',
      'Set two locations',
      'Choose your starting point and destination. The road route follows the driving network. Drag the map pins to refine either end.',
    ],
    [
      'zap',
      'Look for chargers',
      'For EVs, the search radius covers both sides of the main route. All eligible public charging stations within that radius are considered. Unknown availability requires a manual check.',
    ],
    [
      'route',
      'Compare feasible paths',
      'Each road leg must fit the available charge. Fewest stops uses road distance to break ties. Shortest distance may add stops. Each charging visit assumes a full recharge.',
    ],
    [
      'clock',
      'Review the estimate',
      'Driving times exclude charging, delays and live traffic. Energy uses the vehicle’s baseline average. Set an optional EV arrival reserve. Weather and road conditions are not modelled.',
    ],
  ];
  el.innerHTML = `<section class="page narrow"><nav class="subnav">${['help', 'guide', 'about'].map((k) => `<a href="#/${k}" class="${page === k ? 'selected' : ''}">${names[k]}</a>`).join('')}</nav>
 <h1>${topic}</h1>
 <div class="card reading">${
   page === 'help'
     ? faq.map(([q, a]) => `<details><summary>${q}</summary><p>${a}</p></details>`).join('')
     : page === 'guide'
       ? guide
           .map(
             ([i, h, p]) =>
               `<article><span class="badge-icon">${icon(i, 21)}</span><div><h3>${h}</h3><p>${p}</p></div></article>`,
           )
           .join('')
       : `
 <img src="assets/mark.svg" width="64" alt=""><h2>SmartRoute</h2><p>Plan road trips in Pakistan using your vehicle’s range, the road network and nearby charging stations.</p>
 <h3>Data and privacy</h3><p>Planning sends coordinates to this server and OSRM. The street map requests visible OpenStreetMap tiles. An explicit address search sends your search terms to Nominatim. City suggestions run locally. The app stores saved trips, your theme and selected vehicle ID in this browser.</p>
 <h3>Credits</h3><p><a href="https://www.openstreetmap.org/copyright">© OpenStreetMap contributors</a> · <a href="https://project-osrm.org/">OSRM</a> · <a href="https://pakev.pk/">PakEV</a> · <a href="https://www.geonames.org/">GeoNames (CC BY 4.0)</a> · <a href="https://www.naturalearthdata.com/">Natural Earth</a> · Leaflet · Lucide</p>
 <p>The regional overview is for orientation. Zoom in for street detail. No live navigation or charger bookings are provided.</p>`
 }</div>
 <div class="page-links"><a href="#/planner">${icon('route')}Plan a trip</a><a href="#/energy">${icon('calculator')}Energy calculator</a></div></section>`;
}
function theme(dark) {
  document.documentElement.dataset.theme = dark ? 'dark' : 'light';
  const b = $('#theme');
  if (b) {
    b.innerHTML = icon(dark ? 'sun' : 'moon');
    b.title = dark ? 'Light mode' : 'Dark mode';
    b.setAttribute('aria-label', b.title);
  }
}
let dispose;
function render() {
  const page = location.hash.replace(/^#\//, '');
  const key = Object.hasOwn(pages, page) ? page : 'planner';
  if ($('#dialog').open) $('#dialog').close();
  dispose?.();
  dispose = null;
  document.title = names[key] + ' · SmartRoute';
  $('#top').innerHTML =
    `<a href="#/planner" class="brand" aria-label="SmartRoute trip planner"><img src="assets/mark.svg" alt="">Smart<span>Route</span></a>
 <nav aria-label="Main navigation">${links.map(([k, s, name]) => `<a href="#/${k}" ${key === k || (k === 'vehicles' && key === 'energy') ? 'aria-current="page"' : ''}>${icon(s, 18)}${name}</a>`).join('')}</nav>
 <div class="utility">${btn('theme', 'moon', 'Dark mode')}<i></i><a href="#/help" title="Help centre" aria-label="Help centre">${icon('circle-help', 20)}<span>Help</span></a></div>`;
  theme(document.documentElement.dataset.theme === 'dark');
  $('#theme').onclick = () => {
    const dark = document.documentElement.dataset.theme !== 'dark';
    theme(dark);
    write('dark', dark);
  };
  const el = $('#screen');
  el.scrollTop = 0;
  el.focus({ preventScroll: true });
  dispose = pages[key](el, key);
}
theme(read('dark', false));
await Promise.all([
  loadVehicles(),
  loadStations(),
  fetch('data/cities.json')
    .then((r) => r.json())
    .then((data) => (state.cities = data))
    .catch(() => {}),
]);
window.addEventListener('hashchange', render);
window.addEventListener('render', render);
render();