# WORLD TRUCK NAVIGATION — Alpha 0.1

Started: 2026-11-30. Independent project, based on the upstream OsmAnd fork.

## MVP
- Android, European truck navigation, internet permitted; no paid services or required subscriptions.
- Preserve upstream routing and map behavior for the initial baseline; configure truck dimensions, mass, axle load and restrictions where supported.
- Bulgarian UI and device TTS; GPS, destination search, coordinates, route guidance and rerouting.
- First build is a personal engineering baseline, not a road-certified navigation product.

## Build sequence
1. Reproduce the upstream Android build with documented dependencies and debug signing. Do not modify payment or entitlement code.
2. Install baseline on Honor Magic 8 Pro and validate profile, routing, guidance and rerouting while parked or with a passenger.
3. Measure route calculation on 100/500/2000 km cases, then optimize measured bottlenecks.
4. Review UI/artwork/voice licenses and replace restricted assets before distribution; retain GPL notices and required source access.

## Safety gates
No silent fallback to car routing. Missing OSM restriction data must never be treated as proof of unrestricted access. Validate against road signs and known truck routes; do not rely solely on test builds for driving decisions. Online map and routing providers must permit the intended use and fit free quotas.

## Status
- Fork and development branch created.
- Upstream build configuration inspected: Java 17, Android Gradle project, TARGET_APP_NAME supported.
- No APK compiled, no performance measurements, no navigation functionality modified yet.
