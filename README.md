# Prydwen Genshin (Offline-First Android App)

Standalone native Android app built with **Kotlin + Jetpack Compose + Material 3 + Room + OkHttp + Jsoup** and compiled via **GitHub Actions CI**.

No ads. No logins. No telemetry.

## Features

- **Main Tier List Screen**
  - **Only two tier list tabs**: **Overall** and **Stygian Onslaught**
  - Top bar with manual **Sync** button, patch badge, and **Last updated** timestamp
  - Element (`Pyro`, `Hydro`, `Anemo`, `Electro`, `Dendro`, `Cryo`, `Geo`), rarity (`5★`, `4★`), and search filters
  - Tier groups (`T0` – `T5`) subdivided by role (`On-Field DPS`, `Damage Support`, `Pure Support / Sustain`)
- **Character Detail Screen (5 Tabs)**
  - **Profile**: Intro, Lv.90/90 base stats, ascension materials, skills & multipliers, constellations
  - **Review**: Pros & Cons, kit explanation, gameplay loop, combos & rotations
  - **Build**: Weapon rankings, artifact set recommendations, main/substats, talent priority
  - **Statistics**: Overall vs Stygian Onslaught tier summary, performance bars, benchmarks
  - **Team & Synergies**: Clickable teammates and synergy partners that navigate directly to their character guide
- **Offline-First Storage**
  - All tier lists, character guides, and sync timestamps are persisted in **Room (SQLite)**
  - Ships with a bundled **v7.3 Overall snapshot** (116 entries + Mavuika's full 5-tab guide) in `app/src/main/assets/seed_data.json` so the app works immediately on first launch
- **Direct Native HTTP Sync + Interactive Browser View**
  - Uses **OkHttp** directly against `https://www.prydwen.gg/genshin-impact/tier-list` and `.../characters/<slug>`
  - If Prydwen returns a Cloudflare / browser verification challenge (HTTP 403 / `cf-mitigated: challenge`), the app **does not** attempt hidden anti-bot bypasses; instead it prompts the user to either continue offline or open a **visible in-app Browser View** where they can manually interact with the page and tap **Save Page Offline**

## Building via GitHub Actions

Push this repo to GitHub — `.github/workflows/build.yml` runs on every push/PR to `main`/`master` (or manual dispatch) and uploads `prydwen-genshin-debug-apk` (`app-debug.apk`) as a downloadable artifact.

## Local Build

```bash
./gradlew :app:assembleDebug
```
