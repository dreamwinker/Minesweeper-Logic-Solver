# Minesweeper Logic Solver

Offline-first Minesweeper assistant and game for the browser and Android.

## Quick links

- **Web app:** [Open Minesweeper Logic Solver](https://dreamwinker.github.io/Minesweeper-Logic-Solver/)
- **Android APK:** [Download the latest APK](https://github.com/dreamwinker/Minesweeper-Logic-Solver/releases/latest/download/app-debug.apk) · [All releases](https://github.com/dreamwinker/Minesweeper-Logic-Solver/releases)
- **中文说明：** [README.zh-CN.md](README.zh-CN.md)

The APK link becomes available after an Android release is published from a `v*` tag. No GitHub Release has been published yet.

## V1.2.0

- Configurable total mine count (default 10) participates in global constraint reasoning across independent frontier regions.
- Forced safe cells and mines stay highlighted while entering more clues; contradictory entries show a pop-up warning.
- Automatically fills a proven-safe cell's number only when every neighboring cell is classified.
- Play mode with first-click safety, flagging, flood reveal, and win/loss states.
- Custom board dimensions (2–30 rows and columns; default 9×9) and Chinese/English interface.
- Text-board paste: use 0–8 for revealed clues, F for independently confirmed mines, and . for unknown cells.
- Android tag builds create a GitHub Release with the debug APK attached.

**Important:** Unknown cells are never assumed to be zero. F is reserved for independently confirmed mines.

## Run locally

Requires Node.js 20+.

```bash
npm ci
npm run dev
```

Build and test:

```bash
npm test
npm run build
```

## Android

Generate the native project once, then commit the entire `android/` directory:

```bash
npx cap add android
npm run build
npx cap sync android
```

The Android workflow requires that committed native project. A tag matching `v*` builds a debug APK and publishes it as a GitHub Release asset. Debug APKs are for testing; public distribution should use a signed release build. Never commit a signing keystore or passwords.

## Text board format

One line per row, exactly the configured number of cells. Example for a 4×5 board:

```text
..1F.
..121
.....
.....
```

Characters: `0`–`8` revealed clues, `F` confirmed mine, `.` unknown. Spaces and commas can be used as separators in a row.

## Solver model

For each revealed clue: sum(adjacent unknown cells) = clue − adjacent confirmed flags. The solver enumerates assignments in connected frontier components and then combines their possible mine totals against the configured global mine count. A cell is marked only when every globally valid assignment agrees. This is deterministic logic, not probability. Regions exceeding the search budget remain unclassified.

## License

MIT.
