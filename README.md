# SmartRoute

A local trip planner for Pakistan. One Spring Boot application serves the GUI and REST API at [http://localhost:8081/](http://localhost:8081/). There is no separate frontend server, npm install or API key to set up.

**Keep this application on your own computer.** The vehicle and station APIs are shared and have no authentication yet. The default binding is 127.0.0.1. Saved trip inputs live in this browser. They can include precise coordinates.

## Start in IntelliJ on Windows

1. Extract the archive into a fresh folder. Stop the previous SmartRoute process so it releases port 8081. Keep your existing MySQL database. The archive contains source code and assets, with no copy of your database or IntelliJ settings.
2. Start MySQL. The default JDBC connection uses the `smartroute` schema on `localhost:3306`. For a fresh installation only, run `CREATE DATABASE IF NOT EXISTS smartroute;` in MySQL Workbench. Use an account with access to this schema. Hibernate still uses `ddl-auto=update`, so back up important data before first use.
3. In IntelliJ, open **backend/pom.xml** as a Maven project. Set the project SDK and Maven runner JDK to **25**. Reload Maven and let it finish downloading dependencies.
4. In `backend/src/main/java/com/smartRoute/startApplication.java`, create an Application run configuration for `com.smartRoute.startApplication`. In **Run → Edit Configurations**, set `DB_USERNAME` and `DB_PASSWORD` to your MySQL credentials. If the environment field is hidden, use **Modify options → Environment variables**. Keep credentials out of shared run configurations and source code.
5. Run `startApplication` and wait for Tomcat to start. Open [http://localhost:8081/](http://localhost:8081/) in a current desktop browser. Opening `index.html` directly from Explorer will bypass Spring and break the API and modules.

If you already configured those environment variables in PowerShell, you can also start the server from the extracted SmartRoute folder.

```powershell
Set-Location .\backend
.\mvnw.cmd spring-boot:run
```

Optional settings are `DB_URL` for a different JDBC URL, `OSRM_BASE_URL` for a compatible driving server with Route and Table support, and `SERVER_PORT` for a different HTTP port.

## Battery reach and station choices

1. Choose an EV and set the search radius and optional arrival reserve. The initial value is 0%. A 10% reserve protects 10% of full capacity on each leg. Charging stops still assume a full recharge.
2. Choose **Calculate route**. On an EV result, **Show other chargers** controls the additional public directory layer. The route list remains visible even when this switch is off. Open **Route chargers** for every matching eligible public site. Zoom to separate clusters.
3. **Battery reach** shows usable kilometres without another charge. The teal section follows the trip geometry. A dashed amber circle marks the estimated limit if the selected battery runs out before the destination. **Hide range** hides this overlay. The orange station is the farthest reachable by progress along the route. When it is a planned stop it has an orange ring around its numbered pin. Blue means reachable and red means out of range, below reserve or no road. Grey can mean another directory site or missing road data. Availability is separate from reachability.
4. **Check from** changes the reference point from the original start to any planned stop after a full recharge. Selecting a leg also switches the reference. Each station estimate uses an independent road route from that point. The direct drive may take a different road from the highlighted path. The arrival clock assumes departure now in Pakistan time. The signed detour compares the drive via the charger with the direct OSRM road to the destination. It may be negative when a slower route is shorter.
5. Tap a station to inspect energy, remaining battery and charging estimates. **Use this station** requests a reachable charger as the next stop, keeping earlier stops and the destination. The server checks the entire trip before replacing the current plan. **Return to automatic route** removes manual constraints. Edit trip also lets you clear chosen stops. Saved trips include the reserve and any manually chosen stop IDs.
6. The last reachable site might have no working charger or onward route. Verify it separately. An ideal charging time assumes constant rated station power, ignoring vehicle limits, tapering and losses. Driving time excludes charging. If the planner cannot complete the trip, the direct-road reference can still help identify candidates.

## First trip

- **Existing database** — Open **Vehicles** and **Stations** to confirm your records loaded. Importing the project never seeds vehicles or automatically refreshes stations.
- **Fresh database** — Add a vehicle under **Vehicles**. For the example MG ZS EV use 69.90 kWh and 0.177 kWh/km. To import chargers from PakEV, run the following command once with the server running. This writes to MySQL and updates matching external IDs. Reload **Stations** afterwards.

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/api/admin/sync/pakev"
```

1. The planner opens with a saved Sukkur to Karachi road preview. Choose your vehicle, 60% charge, a 10 km charger search radius and **Fewest stops**. Select **Calculate route** for a fresh backend result. Only the initial preview uses bundled route data.
2. Select an itinerary leg to highlight its road section. Open a stop to check power, price, connectors and other reported details. Green map icons identify charging locations. They do not confirm real-time availability. The play button animates the path. Use the bookmark to save the input settings or the printer to print the itinerary.
3. For your own trip, use **From** and **To**. Select a city or station, enter coordinates as latitude then longitude, click the map or drag a pin. Press Enter on a text query for an online address lookup in Pakistan. The target icon inside **From** requests your browser location and sets the start. The map toolbar location icon only moves the camera.
4. Scroll the planner sheet on narrow screens to reach the battery, radius and priority controls. Tap its top handle to expand the map and tap again to bring the sheet back. The moon or sun switches theme.

## How the calculation works

The planner posts to `/api/routes/calculate`. A sample Postman request is below. Replace `6` with the actual ID from `GET /api/vehicle` if your vehicle is stored under another ID.

```json
{
  "vehicleId": 6,
  "currentEnergyPercentage": 60,
  "startLatitude": 27.7052,
  "startLongitude": 68.8574,
  "destinationLatitude": 24.8607,
  "destinationLongitude": 67.0011,
  "radiusKm": 10,
  "preferFewestStops": true
}
```

- **EV** — The primary OSRM route defines the search area. The radius is the station’s geographic distance from the nearest route segment, between 1 and 30 km. A road detour can be longer. The graph includes all eligible public stations in the corridor plus both endpoints. OSRM Table supplies directed road lengths. The algorithm checks energy for each leg and assumes a full recharge at each charging stop. The service retrieves the final road geometry and checks the resulting distances against the battery again.
- **Priority** — The GUI defaults to minimizing charging stops, then distance. Choose **Shortest distance** for the opposite order. Older API calls that omit `preferFewestStops` retain shortest distance. Neither option optimizes charging time. A search failure applies to the selected graph. Other routes or stations may exist.
- **Petrol** — Direct routes and fuel estimates work. If a tank cannot cover the trip, you see a fuel shortfall and the direct road. Petrol station planning is deferred.
- **Energy** — For a known distance, open the calculator under **Vehicles**. An EV uses distance times kWh/km. A petrol vehicle uses distance divided by km/L. Check units carefully. A consumption of 17.7 kWh per 100 km means 0.177 kWh/km.

Driving duration excludes charging and live delays. EV reserve defaults to zero. Weather and road conditions are not considered. Verify station access, availability and connector compatibility with the operator. The map provides planning and playback only.

## Storage, connectivity and limits

- MySQL stores vehicles and the station directory. Saved trips, theme and the last selected vehicle ID stay in local browser storage for this origin. Reopening a saved trip loads the inputs. Calculate again for a new route. Clear saved trips on shared computers.
- The regional map, fonts, icons and city index ship with the project. Calculations require online OSRM or your own server. The street layer requests OpenStreetMap tiles. Explicit address searches go to Nominatim. Local suggestions and coordinates do not require remote geocoding. If address search is down, use local city search or coordinates.
- OSRM receives trip and candidate coordinates. The directory sync fetches one page of up to 500 PakEV records. Unknown or missing station attributes are retained. The station page lists different access types. Only eligible public stations are used for charging suggestions.
- This build targets a personal local setup. Account login, user sessions, user ownership, admin permissions and a moderated station submission UI remain future work. Avoid exposing the server to a network. Before public deployment, add those protections, use HTTPS and arrange map, geocoding and routing services suitable for the traffic.

## API additions

The existing calculation endpoint accepts optional `reservePercent` (whole percent) and `viaStationIds` (ordered, distinct IDs of public charging stops). Selected stops form a required prefix before automatic optimization resumes. The 20-coordinate cap applies per Table request. Larger graphs use pairs of 10-node blocks. Request count grows quadratically. A failed table aborts planning.

`POST /api/routes/chargers` receives a `trip` object using the calculation schema and `coordinates` as OSRM longitude-latitude pairs for the remaining road geometry. Here the start and charge refer to the selected departure point and via IDs denote earlier stops to exclude. An empty array requests a direct-road reference. The server reads vehicle and station records and sends up to 18 chargers plus both endpoints per OSRM table request. An unavailable matrix cannot establish reachability. The client marks incomplete results and supports retry. Changing the departure point checks the remaining route. Results are cached only for that open itinerary. The planner recalculates any manual route independently of the supplied display geometry.

## Testing

Optional range interpolation tests can run with Node 22.12+ via `node --test src/test/js/range.test.mjs` from the backend directory. Node is not required to run the application.


Run inside `backend` with JDK 25. The first command uses an isolated H2 database in MySQL compatibility mode. The second also enables a test that contacts the public OSRM server.

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd "-DliveOsrm=true" clean package
```

A quick manual check is to enter a 100 km trip in the energy calculator with a 69.90 kWh EV at 60% and 0.177 kWh/km. Expect **41.94 kWh available**, **17.70 kWh required** and **236.95 km range**. For a 50 L petrol car at 60% and 5 km/L, a 200 km estimate should require 40 L and report a shortfall.

For a database connection or Hibernate dialect error, check MySQL, the JDBC URL and the run configuration variables. For a port conflict, stop the older server. For a blank station list, check the station sync result. For a failed address lookup, use coordinates or a map pin. For unavailable online directions, check the OSRM connection and retry.

See [CHANGES.md](CHANGES.md) for project files, test coverage and map data credits.