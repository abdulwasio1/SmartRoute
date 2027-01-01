// Low-zoom cartography for Pakistan. Draw geographic data in Web Mercator,
// then let Leaflet zoom and pan it just like any other map layer.
import { state, mobile } from './core.js';
let pending;
function raster(src) {
  const im = new Image();
  im.src = 'data/' + src + '.webp';
  return im.decode().then(() => im);
}
function atlas() {
  return (pending ??= Promise.all([
    fetch('data/overview.json').then((r) => r.json()),
    raster('land'),
    raster('shade'),
  ]).then(([data, land, shade]) => {
    const prep = (x, y) => L.CRS.EPSG3857.latLngToPoint(L.latLng(y, x), 0);
    const top = prep(54, 41),
      end = prep(84, 18);
    const terrain = document.createElement('canvas');
    terrain.width = land.width;
    terrain.height = land.height;
    const c = terrain.getContext('2d', { willReadFrequently: true });
    c.drawImage(shade, 0, 0);
    const relief = c.getImageData(0, 0, terrain.width, terrain.height).data;
    c.drawImage(land, 0, 0);
    const grid = c.getImageData(0, 0, terrain.width, terrain.height);
    // Tint relief and vegetation without obscuring the roads.
    const d = grid.data;
    for (let n = 0; n < d.length; n += 4) {
      const green = Math.min(1, Math.max(0, (d[n + 1] - d[n] + 15) / 35));
      const hill = (relief[n] - 211) * 0.29;
      d[n] = 247 - green * 66 + hill;
      d[n + 1] = 247 - green * 9 + hill;
      d[n + 2] = 241 - green * 44 + hill;
    }
    c.putImageData(grid, 0, 0);
    const paths = {};
    for (const k of Object.keys(data)) {
      if (k === 'city') continue;
      paths[k] = data[k].map((line) => {
        const points = line.map(([x, y]) => prep(x, y));
        return { points, bounds: L.bounds(points) };
      });
    }
    const cities = [...state.cities, ...data.city]
      .sort((a, b) => b[3] - a[3])
      .map(([name, y, x, pop]) => ({ name, p: prep(x, y), pop }));
    return { terrain, paths, top, end, cities };
  }));
}
const regions = [
  ['S I N D H', 26.9, 69.58],
  ['B A L O C H I S T A N', 27.6, 65.2],
  ['P U N J A B', 30.74, 72.15],
  ['Arabian Sea', 24.56, 66.15],
  ['Thar Desert', 25.42, 70.32],
  ['Kirthar Range', 26.6, 66.92],
  ['Rann of Kutch', 23.88, 69.6],
];
export async function makeAtlas() {
  const { terrain, paths, top, end, cities } = await atlas();

  const Atlas = L.GridLayer.extend({
    createTile({ x, y, z }) {
      const tile = document.createElement('canvas');
      const scale = Math.min(devicePixelRatio, 2),
        unit = 256,
        zoom = 2 ** z;
      tile.width = tile.height = Math.round(unit * scale);
      const c = tile.getContext('2d');
      c.scale(scale, scale);
      const dx = x * unit,
        dy = y * unit;
      const viewport = L.bounds(
        [(dx - 10) / zoom, (dy - 10) / zoom],
        [(dx + unit + 10) / zoom, (dy + unit + 10) / zoom],
      );
      c.lineCap = 'round';
      c.lineJoin = 'round';
      c.fillStyle = '#b8dff6';
      c.fillRect(0, 0, unit, unit);
      function trace(key) {
        c.beginPath();
        for (const path of paths[key]) {
          if (!viewport.intersects(path.bounds)) continue;
          path.points.forEach((p, i) => c[i ? 'lineTo' : 'moveTo'](p.x * zoom - dx, p.y * zoom - dy));
        }
      }
      function stroke(color, w, dash = []) {
        c.strokeStyle = color;
        c.lineWidth = w;
        c.setLineDash(dash);
        c.stroke();
      }
      function fill(color) {
        c.fillStyle = color;
        c.fill();
      }
      c.save();
      trace('land');
      c.clip();
      c.drawImage(
        terrain,
        top.x * zoom - dx,
        top.y * zoom - dy,
        (end.x - top.x) * zoom,
        (end.y - top.y) * zoom,
      );
      trace('urban');
      fill('#e0e1dd');
      trace('lake');
      fill('#a6d8f6');
      trace('river');
      stroke('#99ceed', 1.35);
      trace('indus');
      stroke('#a6dafa', z > 7 ? 5 : 3);
      trace('province');
      stroke('#aaa6aa', 1.2, [5, 5]);
      trace('border');
      stroke('#a9a3ab', 1.6, [8, 4, 1, 4]);
      trace('road');
      stroke('#ced2c9', z > 6 ? 2.8 : 1.6);
      stroke('#fffefa', z > 6 ? 1.75 : 1);
      trace('major');
      stroke('#d4b888', z > 6 ? 4 : 2.4);
      stroke('#ffedbd', z > 6 ? 2.6 : 1.45);
      c.restore();
      return tile;
    },
  });
  const base = new Atlas({
    attribution:
      '<a href="https://www.naturalearthdata.com/">Natural Earth</a> · <a href="https://www.geonames.org/">GeoNames</a>',
    noWrap: true,
    maxNativeZoom: 9,
    keepBuffer: 2,
  });
  // Render type at native screen resolution, including at fractional zoom levels.
  // Keep the city names clear of interactive markers and the road line.
  base.placeNames = function (map, path, pins, container) {
    container.replaceChildren();
    if (!map.hasLayer(base)) return;
    const zoom = map.getZoom(),
      scale = 2 ** zoom,
      origin = map.getPixelOrigin(),
      size = map.getSize();
    const offset = map.containerPointToLayerPoint([0, 0]);
    const screen = (p) => p.multiplyBy(scale).subtract(origin).subtract(offset);
    const occupied = pins.map(({ x, y }) => ({ x, y, w: 21, h: 19 }));
    const lines = path.map((ll) => map.latLngToContainerPoint(ll));
    const road = L.LineUtil.simplify(lines, 2);
    function room(x, y, w, h) {
      if (x - w < 0 || x + w > size.x || y - h < 0 || y + h > size.y) return false;
      if (occupied.some((b) => Math.abs(b.x - x) < w + b.w && Math.abs(b.y - y) < h + b.h)) return false;
      const area = L.bounds([x - w, y - h], [x + w, y + h]);
      for (let i = 1; i < road.length; i++) {
        if (L.LineUtil.clipSegment(road[i - 1], road[i], area)) return false;
      }
      occupied.push({ x, y, w, h });
      return true;
    }
    function label(name, x, y, font, kind) {
      const tag = document.createElement('span');
      tag.className = 'place-name ' + kind;
      tag.textContent = name;
      tag.style.fontSize = font + 'px';
      tag.style.left = x + offset.x + 'px';
      tag.style.top = y + offset.y + 'px';
      container.append(tag);
    }
    if (zoom >= 6.5)
      for (const [name, lat, lng] of regions) {
        const { x, y } = map.latLngToContainerPoint([lat, lng]);
        if (room(x, y, name.length * 4, 16))
          label(name, x, y, 13, name.includes(' ') ? 'region' : 'natural');
      }
    const minPop = zoom > 8 ? 5000 : zoom > 7 ? 35000 : zoom > 6 ? 80000 : zoom > 5 ? 180000 : 400000;
    for (const { name, p, pop } of cities) {
      if (pop < minPop) continue;
      let { x, y } = screen(p);
      const font = (pop > 470000 ? 16 : pop >= 115000 ? 14 : 12) - (mobile() || zoom < 6 ? 1 : 0);
      const w = font * name.length * 0.29 + 10;
      if (pins.some((q) => q.endpoint && Math.hypot(q.x - x, q.y - y) < 26)) continue;
      for (const dx of [0, w + 12, -w - 12]) {
        if (room(x + dx, y, w, 14)) {
          label(name, x + dx, y, font, font >= 14 ? 'major-city' : '');
          break;
        }
      }
    }
  };
  return base;
}
