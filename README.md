# Parkiranje: SMS parking for Serbia (Android)

Kotlin + Jetpack Compose app. minSdk 26 (Android 8), targetSdk 35.

## What it does
- **Main screen is a Serbian licence plate** (SRB strip, city code, shield with the Cyrillic code). You can save several plates and switch between them.
- **GPS suggests the city** (the nearest city centre within its radius) and shows the street, so you can check against the zone sign. The zone you used last in that city is pre-selected. Otherwise you pick the city from a searchable list (sorted by distance) and choose the zone by hand.
- **Sends the SMS** (plate with no spaces, e.g. `BG1234AB`) to the zone's number, either directly or through your SMS app (set in Podešavanja).
- **Push before expiry** ("Parking ističe za N min… Da li želite da produžite?") with *Produži* / *Ne* buttons. A second push comes when the ticket expires, offering *Plati ponovo*. There is also an ongoing notification with a countdown.
- Respects each zone's **maximum stay**: no extend offer when the limit is reached; it tells you to move the car instead.
- **Day tickets** are valid until the end of charging that day.

## Zone suggestion and the zone map
The app suggests a zone in this order:
1. **A remembered spot.** Wherever you pay, the app stores the location (on the phone only). If you park within 60 m of it again, it suggests the same zone. This works in every city.
2. **The zone map.** `app/src/main/assets/zones/<cityId>.geojson` (properties `sms`, `name`, `accuracy`, `source`). If the phone isn't inside any zone, the nearest one within 50 m is used.
3. **Your last zone** in that city.

The "Mapa zona" screen runs on OpenStreetMap (osmdroid, no API key). Tap a zone to select it.

| City | Source | Accuracy |
|---|---|---|
| Niš | operator's Google My Maps (nisparking.rs) | official |
| Subotica | polygons on suparking.rs | official |
| Beograd | street list from parking-servis.co.rs/pretraga-ulica + OSM streets | derived from streets (corridors about 20 m along streets) |
| Novi Sad | street lists from parkingns.rs + OSM | derived from streets |
| Kragujevac | zone decree (Sl. list 14/2026, 19/2026) + OSM | derived from streets |
| Čačak | operator's API (marked "estimated") | approximate |
| Zrenjanin | street list + OSM | approximate |

Pančevo and the other cities have no map yet (only remembered spots).
In Belgrade the Plava zona map is incomplete. Geometry derived from OSM is © OpenStreetMap contributors (ODbL).
The scripts that generated the GeoJSON are not in the repo.

## City data
`app/src/main/java/rs/majstor/parkiranje/data/Cities.kt` has 37 cities, checked on 30 Nov 2026 against the operators' official sites.
Cities marked `verified = false` (Kraljevo, Inđija, Novi Pazar, Vrbas, Ruma, Smederevska Palanka) show a warning in the app.
Bor and Prokuplje are missing because their numbers aren't published anywhere.

Notes:
- Most operators want Č/Ć/Š/Ž/Đ **sent as they appear on the plate**. Sending C/S/Z can pay for another car. That's why the "Zameni Č, Ć…" option is off by default.
- Belgrade: buying past the zone's standard time (e.g. red zone +30 min) is done by replying `*` to the confirmation SMS in the last 5 min. The app doesn't do this automatically; it's shown as a note on the zone.

## Build
```bash
./gradlew assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release.apk (debug-signed)
```
To publish on Google Play: use your own keystore, and note that `SEND_SMS` needs a Play policy declaration (or switch to "send through SMS app" mode only).
