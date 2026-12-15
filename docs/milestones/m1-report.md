# Milestone 1 report: Foundation

## What was built

- Gradle setup with every v1 library in the version catalog (latest stable as of 2026-12-07): Compose BOM 2026.12.00
  (material3 1.5.0), Navigation 2.10.2, Hilt 2.61, Room 2.8.5 (schemas exported to `app/schemas`), DataStore 1.3.0,
  WorkManager 2.12.0, Glance 1.2.0, Palette 1.1.0, Coil 3.6.3, Retrofit 3.0.0 + kotlinx.serialization 1.13.0,
  OkHttp 5.5.1, ProfileInstaller. ktlint 1.8.0 runs in the build (`ktlintCheck`).
- Hilt wired in (`HammockApplication`, `@AndroidEntryPoint MainActivity`).
- Secrets: `local.properties` keys become `BuildConfig` fields; `local.properties.example` documents each one.
- `HammockTheme` wraps `MaterialExpressiveTheme` with the Tangerine light/dark schemes, optional dynamic colour,
  `MotionScheme.expressive()`, DM Sans/Figtree type scale, shapes, and `LocalHammockTokens`
  (spacing, 14 dp poster corner, media-type tints, poster-card colour, 48 dp touch target, reduce-motion flag).
- Bundled variable fonts (`res/font`) and their OFL texts (`res/raw`); DM Sans `opsz` follows each style's size (max 40).
- Theme preview screen showing every colour role with hex values, the media-type tints, all 15 text styles,
  shapes, spacing and sample components (buttons, wavy progress, poster card), with dark-mode and
  dynamic-colour switches. `@PreviewLightDark` and a 200 % font-scale preview.
- Window background matches the theme in both modes (no white flash in dark mode).

## Tests

`ktlintCheck`, `assembleDebug`, `testDebugUnitTest`: all pass. 6 unit tests:
- `ColorContrastTest`: WCAG 4.5:1 for every on-colour / container pair in both schemes and all eight tint chips.
- `TokensTest`: spacing on the 4 dp grid, tints switch with mode.

## Screenshots

`docs/screenshots/m1/` — light and dark, three screens each (Pixel 10a emulator).

## Assumptions and things skipped

- minSdk kept at **33** (repository) instead of 26 (prompt). Code still guards API 31+ calls, so lowering it later is easy.
- Kotlin **2.4.21**, not 2.5.0: Hilt 2.61 can't read Kotlin 2.5 metadata.
- compileSdk set to 37.1 (Compose 1.13 requires it); targetSdk stays 37.
- Retrofit chosen over Ktor (OkHttp is shared with Coil).
- Expressive "emphasized" text styles: same family as the base style, one weight step heavier.
- Package / application ID kept as `com.example.hammock`.
- App icon is still the template icon. Baseline profile is planned for Milestone 8.
- The project is not a git repository yet.

## Open questions

1. minSdk: keep 33, or lower to 26 as the prompt says?
2. Background: the table says `#FAF8F5`, the note under it says `#F7F7F4`. I used `#FAF8F5`.
3. Light `onSurfaceVariant` `#6A615A` on `surfaceContainerHighest` `#E3DDD7` is 4.49:1, just under 4.5.
   Change it to `#675E57` (4.70:1; 5.98:1 on the background) or keep it and never put muted text on that surface?
4. Libraries for Milestone 2 tests, not in the prompt: kotlinx-coroutines-test, Turbine, OkHttp MockWebServer,
   AndroidX test core / Robolectric (for in-memory Room on the JVM). OK to add?
5. Later milestones will need: an icon set (Material Symbols vector drawables copied in, Apache 2.0, vs
   the `material-icons-extended` library), a colour-utilities library for the poster-derived scheme, and either a
   hand-built licences screen or Google's oss-licenses plugin. I'll propose specifics when I get there.
