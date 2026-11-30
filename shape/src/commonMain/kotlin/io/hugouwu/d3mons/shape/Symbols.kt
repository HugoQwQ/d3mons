package io.hugouwu.d3mons.shape

import io.hugouwu.d3mons.geometry.Path
import io.hugouwu.d3mons.geometry.PathBuilder
import io.hugouwu.d3mons.geometry.PathSink
import io.hugouwu.d3mons.geometry.arc
import io.hugouwu.d3mons.geometry.rect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** One point symbol: geometry at the origin, sized by area, as d3-shape draws them. */
public interface SymbolType {
    public fun draw(
        sink: PathSink,
        size: Double,
    )
}

/** The symbol shapes d3 ships, minus the `*2` variants kept for stroke alignment. */
public object Symbols {
    public val circle: SymbolType =
        object : SymbolType {
            override fun draw(
                sink: PathSink,
                size: Double,
            ) {
                val r = sqrt(size / PI)
                sink.moveTo(r, 0.0)
                sink.arc(0.0, 0.0, r, 0.0, TAU)
            }
        }

    public val cross: SymbolType =
        object : SymbolType {
            override fun draw(
                sink: PathSink,
                size: Double,
            ) {
                val r = sqrt(size / 5.0) / 2.0
                sink.moveTo(-3.0 * r, -r)
                sink.lineTo(-r, -r)
                sink.lineTo(-r, -3.0 * r)
                sink.lineTo(r, -3.0 * r)
                sink.lineTo(r, -r)
                sink.lineTo(3.0 * r, -r)
                sink.lineTo(3.0 * r, r)
                sink.lineTo(r, r)
                sink.lineTo(r, 3.0 * r)
                sink.lineTo(-r, 3.0 * r)
                sink.lineTo(-r, r)
                sink.lineTo(-3.0 * r, r)
                sink.close()
            }
        }

    public val diamond: SymbolType =
        object : SymbolType {
            override fun draw(
                sink: PathSink,
                size: Double,
            ) {
                val tan30 = sqrt(1.0 / 3.0)
                val y = sqrt(size / (tan30 * 2.0))
                val x = y * tan30
                sink.moveTo(0.0, -y)
                sink.lineTo(x, 0.0)
                sink.lineTo(0.0, y)
                sink.lineTo(-x, 0.0)
                sink.close()
            }
        }

    public val square: SymbolType =
        object : SymbolType {
            override fun draw(
                sink: PathSink,
                size: Double,
            ) {
                val width = sqrt(size)
                val corner = -width / 2.0
                sink.rect(corner, corner, width, width)
            }
        }

    public val star: SymbolType =
        object : SymbolType {
            override fun draw(
                sink: PathSink,
                size: Double,
            ) {
                val ka = 0.8908130915292852
                val kr = sin(PI / 10.0) / sin(7.0 * PI / 10.0)
                val kx = sin(TAU / 10.0) * kr
                val ky = -cos(TAU / 10.0) * kr
                val r = sqrt(size * ka)
                val x = kx * r
                val y = ky * r
                sink.moveTo(0.0, -r)
                sink.lineTo(x, y)
                for (index in 1 until 5) {
                    val angle = TAU * index / 5.0
                    val c = cos(angle)
                    val s = sin(angle)
                    sink.lineTo(s * r, -c * r)
                    sink.lineTo(c * x - s * y, s * x + c * y)
                }
                sink.close()
            }
        }

    public val triangle: SymbolType =
        object : SymbolType {
            override fun draw(
                sink: PathSink,
                size: Double,
            ) {
                val sqrt3 = sqrt(3.0)
                val y = -sqrt(size / (sqrt3 * 3.0))
                sink.moveTo(0.0, y * 2.0)
                sink.lineTo(-sqrt3 * y, -y)
                sink.lineTo(sqrt3 * y, -y)
                sink.close()
            }
        }

    public val wye: SymbolType =
        object : SymbolType {
            override fun draw(
                sink: PathSink,
                size: Double,
            ) {
                val c = -0.5
                val s = sqrt(3.0) / 2.0
                val k = 1.0 / sqrt(12.0)
                val a = (k / 2.0 + 1.0) * 3.0
                val r = sqrt(size / a)
                val x0 = r / 2.0
                val y0 = r * k
                val x1 = x0
                val y1 = r * k + r
                val x2 = -x1
                val y2 = y1
                sink.moveTo(x0, y0)
                sink.lineTo(x1, y1)
                sink.lineTo(x2, y2)
                sink.lineTo(c * x0 - s * y0, s * x0 + c * y0)
                sink.lineTo(c * x1 - s * y1, s * x1 + c * y1)
                sink.lineTo(c * x2 - s * y2, s * x2 + c * y2)
                sink.lineTo(c * x0 + s * y0, c * y0 - s * x0)
                sink.lineTo(c * x1 + s * y1, c * y1 - s * x1)
                sink.lineTo(c * x2 + s * y2, c * y2 - s * x2)
                sink.close()
            }
        }

    public val plus: SymbolType =
        object : SymbolType {
            override fun draw(
                sink: PathSink,
                size: Double,
            ) {
                val r = sqrt(size - min(size / 7.0, 2.0)) * 0.87559
                sink.moveTo(-r, 0.0)
                sink.lineTo(r, 0.0)
                sink.moveTo(0.0, r)
                sink.lineTo(0.0, -r)
            }
        }

    public val times: SymbolType =
        object : SymbolType {
            override fun draw(
                sink: PathSink,
                size: Double,
            ) {
                val r = sqrt(size - min(size / 6.0, 1.7)) * 0.6189
                sink.moveTo(-r, -r)
                sink.lineTo(r, r)
                sink.moveTo(-r, r)
                sink.lineTo(r, -r)
            }
        }
}

/** A symbol at the origin; place it with a group transform. */
public class Symbol
internal constructor(
    private val type: SymbolType,
    private val size: Double,
) {
    public fun type(type: SymbolType): Symbol = Symbol(type, size)

    /** Area in square pixels, as in d3. */
    public fun size(size: Double): Symbol = Symbol(type, size)

    public fun generate(sink: PathSink) {
        type.draw(sink, size)
    }

    public fun toPath(): Path {
        val builder = PathBuilder()
        generate(builder)
        return builder.build()
    }
}
