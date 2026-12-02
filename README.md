# Minesweeper Logic Solver

Offline-first Minesweeper assistant for the browser and Android.

## V1.1.0

- Custom board dimensions (2–30 rows and columns; default 9×9).
- Chinese/English interface toggle (Chinese by default).
- Batch zero-entry mode: tap cells you have confirmed are revealed blank cells to enter 0.
- Text-board paste: use 0–8 for revealed clues, F for independently confirmed mines, and . for unknown cells.
- Rectangular-board constraint solving.
- CI runs unit tests before web deployment and Android builds.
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

For each revealed clue: sum(adjacent unknown cells) = clue − adjacent confirmed flags. The solver enumerates valid assignments in connected frontier components and marks a cell only when all valid assignments agree. This is deterministic logic, not probability. Regions exceeding the search budget remain unclassified.

## License

MIT.
