# Battery reach edition

- New `ChargerAnalysisService.java` and updated `RouteCalculationController.java` provide batch road estimates and the farthest eligible reachable station along the final route.
- `RouteCalculationRequestDTO.java`, `EvGraphService.java`, `EnergyAwareRoutingService.java`, `EnergyAwareDijkstra.java` and `RouteCalculationService.java` implement ordered manual charging stops and optional per-leg reserve, including final road-distance checks.
- New `charger-plan.js` and updated `map.js`, `planner.js`, `map.css` provide the range overlay, grouped markers, checked departure points, option list and rerouting. `app.js`, `core.js`, `stations.js` handle saved settings, clearing pins and help.
- New `ChargerAnalysisServiceTest.java` and `range.test.mjs`, plus updated `EvGraphServiceTest.java`, cover reserve boundaries, directional driving estimates, table failure, mandatory stops, selection limits and route interpolation.
- Existing app setup and MySQL schema are unchanged. See README for startup steps and limitations.

## Previous release notes

## SmartRoute GUI edition

The project remains a Spring Boot 4.1.2 Maven application using Java 25 and MySQL. The existing package spelling, including `Algorithums` and `intergrations`, has been preserved. No new production database engine, account table, schema migration script or separate frontend build is required.

## New interface

Open the server root. All browser code resides in `backend/src/main/resources/static/` and uses relative API URLs.

| New files | Purpose |
| --- | --- |
| `index.html` | Shared application entry point, navigation, loading state, dialog and notices |
| `js/app.js` | Page navigation, theme, saved trips, Help, How it works and About |
| `js/core.js` | Shared API client, timeouts, geolocation, storage, number formatting and UI utilities |
| `js/planner.js` | Trip settings, swap, reset, request cancellation, route results, per-leg energy, charging stops and print |
| `js/map.js` | Leaflet map, marker clustering, dynamic layers, draggable pins, animated route playback and selected leg display |
| `js/atlas.js` | Locally rendered regional overview with relief, roads and collision-aware labels |
| `js/places.js` | Local city and station lookup, map pick, coordinate entry, explicit online address search |
| `js/stations.js` | Station map and list, access and power filters, nearest-first sorting, station details and destination selection |
| `js/vehicles.js` | Vehicle creation, editing and deletion with confirmation, vehicle picker and distance-based energy calculator |
| `css/app.css`, `css/map.css`, `css/mobile.css` | Shared typography and components, map and planner, adaptive layouts, print and reduced motion |
| `assets/` | Brand mark, generic vehicle illustration and icon sprite |
| `data/` | Regional cartography, search index and a simplified road preview for the opening example |
| `vendor/` | Local Leaflet, marker clustering, Leaflet image assets, font files and license notices |

The hash pages are `#/planner`, `#/stations`, `#/vehicles`, `#/saved`, `#/energy`, `#/help`, `#/guide` and `#/about`. Refreshing a page keeps its location. Use the bookmark to persist trip settings before leaving the app.

## Server changes

Paths in the table are relative to `backend/src/main/java/com/smartRoute/`. The response record was moved to the directory matching its existing package. If merging manually, remove the old copy under `controllers/` to avoid a duplicate class.

| File | Change |
| --- | --- |
| `dto/StationDetailsDTO.java` | New detail response for reported connectors, payments, hours, currency, charging unit and last sync |
| `controllers/StationController.java` and `services/StationService.java` | Added `GET /api/stations/{id}/details`, loading collection fields inside a read transaction when a detail panel opens |
| `dto/StationRequestDTO.java` | Added coordinate bounds and validation for lengths, counts and decimal columns |
| `Algorithums/EnergyAwareDijkstra.java` | Added optional fewest-stop routing, distance tie-breaking and a single best label per node under the full-recharge assumption |
| `dto/route/RouteCalculationRequestDTO.java` | Added optional `preferFewestStops` and retained the earlier constructor |
| `dto/route/RouteCalculationResponseDTO.java` | Moved from `controllers/RouteCalculationResponseDTO.java` |
| `services/RouteCalculationService.java` and `services/EnergyAwareRoutingService.java` | Reuse one vehicle snapshot, forward route priority and sum road distances using decimal arithmetic |
| `entity/vehicleType.java` and `services/EnergyCalculationService.java` | Support both EV and the legacy ELECTRIC value |
| `services/vehicleService.java` | Use the same type and input checks for inserts and updates. Normalize new electric writes to EV |
| `dto/vehicleRequest.java`, `dto/vehicleResponse.java` and `entity/vehicle.java` | Validate decimal precision, remove stale code and imports, keep the existing entity mapping |
| `services/OsrmService.java` and `dto/osrm/OsrmRouteDTO.java` | Reject non-finite coordinates, handle upstream failures and detect missing route metrics before they become zero-cost legs |
| `Exceptions/GlobalExceptionHandler.java` | Return structured HTTP 400 responses for unreadable JSON and use the current HTTP 422 status constant |
| `intergrations/pakev/PakEvClient.java` | Added bounded connection and read times, explicit response encoding and service failure handling |

`backend/src/main/resources/application.properties` keeps port 8081, binds to loopback by default, allows URL overrides, enables HTTP compression, turns off SQL logging and closes the JPA persistence context outside the service transaction. `backend/pom.xml` adds H2 in test scope only.

The root `.gitignore`, `README.md` and `CHANGES.md` are new. Git history, local IDE configuration, environment files, cached dependencies and compiled output are excluded. The original project archive is separate.

## Previous release verification

Under `backend/src/test/java/com/smartRoute/` the following tests were added or updated.

| File | Coverage |
| --- | --- |
| `BackendApplicationTests.java` | Spring context with isolated H2, browser resources, CRUD, invalid API requests, numeric precision and station details |
| `Algorithums/EnergyAwareDijkstraTest.java` | Stop priority and distance tie-breaking alongside existing graph checks |
| `services/RouteCalculationServiceTest.java` | New tests for decimal road totals, joined geometry, final battery recheck, missing route metrics and petrol shortfall |
| `services/OsrmServiceIntegrationTest.java` | Live OSRM test is opt-in via `-DliveOsrm=true`. Other tests can run without a public routing server |

The Java 25 build passed 103 tests with the live check enabled. The standard run skips that one check. Browser checks used Chromium, a running Spring application, a temporary H2 database in MySQL mode, and simulated location permission. The checks included the planner, itinerary, station filters and details, vehicles, energy estimates, trip storage and small-screen controls. A separate browser check exercised online geocoding and street tiles. No local MySQL records from the original installation were used.

A sample live run imported 234 PakEV records. With the MG ZS EV example at 60%, 10 km radius and fewest stops, the result was 479.8307 km, one stop at New Ali Trucking Station in Moro and 13.02 kWh at arrival. The graph considered 18 of 43 eligible candidates. The reported station status was unknown. Actual results can change with provider data.

## Map data and licenses

- The regional overview uses clipped and simplified [Natural Earth](https://www.naturalearthdata.com/) vector layers, land imagery and shaded relief. The browser draws these public-domain layers for orientation. Generalized roads and boundaries can differ from street-level details.
- The city index uses [GeoNames Pakistan](https://download.geonames.org/export/dump/PK.zip) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The data was filtered, rounded and reorganized into a compact local search list.
- The sample path was generated with [OSRM](https://project-osrm.org/) and simplified for display. Map data and tiles are © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), with OpenStreetMap data under ODbL. Browser address lookup uses [Nominatim](https://nominatim.openstreetmap.org/). Only explicit text searches call that service. Keep the attribution visible and review the [tile policy](https://operations.osmfoundation.org/policies/tiles/) and [geocoding policy](https://operations.osmfoundation.org/policies/nominatim/) before changing service usage. The public services are intended here for light local use.
- Station metadata comes from [PakEV](https://pakev.pk/) via the existing sync. The archive does not bundle a station database.
- Third-party notices for Leaflet, Leaflet.markercluster, Lucide, Inter and Manrope are in `backend/src/main/resources/static/vendor/`. Keep these notices when distributing the corresponding assets.