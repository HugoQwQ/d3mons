# d3mons

A general-purpose data visualization toolkit for Kotlin, inspired by [d3](https://github.com/d3).

d3 is two halves: a set of small, composable **math** libraries (scales, shapes, layouts, projections) and a **DOM** layer (selections, transitions, events). The math is excellent, portable and worth keeping. The DOM layer is not portable — and on Kotlin targets there is no DOM to begin with.

d3mons keeps the math and replaces the DOM with an immutable **scene**: a value tree of paths, text and paint. Any renderer can draw a scene — Skia via Skiko, Compose's `DrawScope`, or SVG text. That is what makes it usable both inside Compose and outside it.

## Status

**Early implementation.** The core spine exists and is tested: values in, a scene out, SVG on the other side. No Compose or Skiko backend yet, no shape generators or axes yet.

Coordinates are `io.hugouwu.d3mons:d3mons-<module>`, sources are in `commonMain`, and the only published target is JVM for now.

| Module | What works today |
|---|---|
| `d3mons-geometry` | `Point`, `Rect`, `Affine`, immutable `Path` over five verbs, `PathSink`, circle/rect builders, containment |
| `d3mons-array` | `Extent`, `extent`, and d3's `ticks` / `tickIncrement` / `nice` algorithms |
| `d3mons-color` | 8-bit sRGB `Color`, hex and `rgb()`/`rgba()` parsing, hex output |
| `d3mons-scale` | `linear` (invert, clamp, nice, ticks) and `band` (padding, align, step, bandwidth, nearest) |
| `d3mons-render` | `Scene`, nodes, fill/stroke/paint, text layout against an injected `TextMeasurer`, hit index, `scene { }` DSL |
| `d3mons-backend-svg` | Deterministic SVG serialisation: paths, text, groups, clips, gradients |

Next, in order: shape generators and curves, axes, number/time formatting, then the Compose and Skiko backends.

## Shape of the library

The seam is a value, not an interface. Everything upstream is portable math; everything downstream is a renderer adapter:

```
scales · shapes · layouts · projections · colour
                    │
                    ▼
                  Scene                        immutable: nodes, paint, hit index
                    │
      ┌─────────────┼─────────────┐
      ▼             ▼             ▼
backend-svg   backend-compose  backend-skiko
```

```kotlin
val x = Scales.linear(Extent(0.0, 10.0), Extent(0.0, 640.0))
val y = Scales.linear(Extent(0.0, 100.0), Extent(320.0, 0.0)).nice(5)

val chart = scene(640.0, 320.0, background = Paint.Solid(Color.White)) {
    path(
        path { moveTo(x(0.0), y(0.0)); lineTo(x(10.0), y(100.0)) },
        Style.stroked(Color.parse("#3b82f6")!!, width = 2.0),
    )
    text("d3mons", Point(12.0, 24.0), TextStyle(size = 14.0))
}

val svg: String = Svg.serialize(chart)
```

Because the scene is a value, a chart can be asserted without pixels: node counts, path verbs, text baselines and hit regions are all data.

## Building

```bash
./gradlew build          # compiles, runs tests and the ktfmt check
./gradlew allTests       # tests only
./gradlew ktfmtFormat    # reformat sources (ktfmt, Kotlin style)
```

Needs a JDK 21 toolchain (any newer launcher works). The wrapper pins Gradle 9.8.2; Kotlin 2.4.21 is in `gradle/libs.versions.toml`. Publishing is not configured yet.

## Who this is for

- Kotlin/Compose apps that need charts, maps or diagrams that no chart framework will give them.
- People who already know d3 and want the same decomposition in Kotlin.
- Anyone who needs the same visualization on screen, in an SVG file, and in a test.

## What it is not

Not a chart framework, not a grammar of graphics, not a DOM/CSS engine, not a data loader, and not a text layout engine. Richer layers can be built on top; they will not be built into the core.

## License

Apache License 2.0 — see [LICENSE](LICENSE).
