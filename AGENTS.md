# AGENTS.md

## Hard invariants

1. **`Scene` is the seam.** Core emits it, backends replay it. A backend may differ in fidelity, never in behaviour — if a backend would need to decide something, the scene is missing a field.
2. **Core stays platform-free.** Modules below the adapter layer import only Kotlin stdlib (plus `kotlinx-datetime` in `time`). Platform-shaped needs arrive as injected interfaces: text metrics, clock, random seed, locale.
3. **`Double` in the API, `FloatArray` in packed storage.** Cast once at the pack boundary; never widen the storage.
4. **Values are immutable.** Configuration setters return copies (`scale.clamp(true)`); `ForceSimulation` is the single mutable public type, advanced by `step()`.
5. **Text is laid out in core** against an injected `TextMeasurer`. A `TextNode` carries resolved baselines, so backends draw and nothing else.
6. **Misconfiguration throws at construction**, naming the field; `NaN` means missing data, never a programmer error.
7. **Dependencies point one way:** `geometry`/`array`/`color`/`format`/`interpolate` → `scale`/`shape` → `render` → backends. `axis` is the one sanctioned math → scene edge.
8. **d3 names survive where they are still true.** `linear`, `band`, `treemap`, `voronoi`, `nice`, `tickFormat` keep their names; `selection`, `enter`, `exit`, `attr`, `transition` have no equivalent and are not invented.

## Working rules

- One Gradle module per d3 module: artifact `d3mons-<module>`, package `io.hugouwu.d3mons.<module>`. Single version across artifacts.
- `explicitApi()` on. Every public symbol gets KDoc stating its invariants and error modes; anything not meant for callers is `internal`.
- Unstable surface wears `@ExperimentalD3mons` until parity fixtures are green.
- Public markdown is `README.md` and `AGENTS.md`.
- Apache-2.0 is declared once in `LICENSE`; source files carry no per-file header.

## Verification

Run these before claiming a change works:

- `./gradlew build` — compile, tests, ktfmt check. Green here is the bar.
- `./gradlew allTests` — tests only.
- `./gradlew ktfmtFormat` — apply formatting. `build` fails when formatting drifts, so never hand-argue style; run the formatter.

A module is wired in `settings.gradle.kts` and its build file gets `explicitApi()`, `jvmToolchain(21)`, `jvm()` and `ktfmt { kotlinLangStyle() }`. Types that appear in a module's public signatures must arrive through `api(project(...))`; `implementation(project(...))` hides them from consumers and breaks their compile.

Parity fixtures under `*/src/jvmTest/resources/parity/` are generated, never hand-edited: run `cd tools/parity && npm install && npm run generate` after changing a ported algorithm, and review the TSV diff. Node stays out of the Gradle build; the fixtures are committed so `./gradlew build` needs no Node.

The SVG gallery goldens in `backend-svg/src/jvmTest/resources/golden/` are generated too: `D3MONS_UPDATE_GOLDENS=1 ./gradlew :backend-svg:jvmTest`, then read the SVG diff before committing it.

Where behaviour exists, it is checked in this order of preference: unit and property tests, d3 parity fixtures (`1e-9`), golden SVGs, and last, perceptual image comparison.
