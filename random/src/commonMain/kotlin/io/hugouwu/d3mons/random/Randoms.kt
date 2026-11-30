package io.hugouwu.d3mons.random

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sqrt

/** A uniform `[0, 1)` stream; the single seam every distribution draws from. */
public fun interface RandomSource {
    public fun nextDouble(): Double
}

private const val MUL: Int = 0x19660D
private const val INC: Int = 1013904223
private const val EPS: Double = 1.0 / 4294967296.0
private const val UINT32_MASK: Long = 0xFFFFFFFFL

/** Seeded distributions, mirroring d3-random, defaulting to a fixed seed for reproducibility. */
public object Randoms {
    /** d3-random's LCG: the same seed always yields the same stream. */
    public fun lcg(seed: Double = 0.5): RandomSource {
        var state = toInt32(if (seed >= 0.0 && seed < 1.0) seed / EPS else abs(seed))
        return RandomSource {
            state = MUL * state + INC
            EPS * (state.toLong() and UINT32_MASK)
        }
    }

    /** Uniform on `[min, max)`. */
    public fun uniform(
        min: Double = 0.0,
        max: Double = 1.0,
        source: RandomSource = lcg(),
    ): () -> Double {
        val width = max - min
        return { min + source.nextDouble() * width }
    }

    /** Uniform integers in `[min, max)`. */
    public fun int(
        min: Int = 0,
        max: Int = 1,
        source: RandomSource = lcg(),
    ): () -> Int {
        val width = max - min
        return { floor(source.nextDouble() * width + min).toInt() }
    }

    /** Gaussian via the Marsaglia polar method, including d3's cached second sample. */
    public fun normal(
        mu: Double = 0.0,
        sigma: Double = 1.0,
        source: RandomSource = lcg(),
    ): () -> Double {
        var cachedX: Double? = null
        var radius = 0.0
        return {
            val y: Double
            val pending = cachedX
            if (pending != null) {
                y = pending
                cachedX = null
            } else {
                var x: Double
                var candidate: Double
                do {
                    x = source.nextDouble() * 2.0 - 1.0
                    candidate = source.nextDouble() * 2.0 - 1.0
                    radius = x * x + candidate * candidate
                } while (radius == 0.0 || radius > 1.0)
                cachedX = x
                y = candidate
            }
            mu + sigma * y * sqrt(-2.0 * ln(radius) / radius)
        }
    }

    public fun logNormal(source: RandomSource = lcg()): () -> Double {
        val gaussian = normal(source = source)
        return { exp(gaussian()) }
    }

    public fun exponential(
        lambda: Double = 1.0,
        source: RandomSource = lcg(),
    ): () -> Double = { -ln(1.0 - source.nextDouble()) / lambda }

    /** Sum of [n] uniforms: the Irwin–Hall distribution. */
    public fun irwinHall(
        n: Int,
        source: RandomSource = lcg(),
    ): () -> Double {
        require(n > 0) { "n must be positive, was $n" }
        return {
            var sum = 0.0
            repeat(n) { sum += source.nextDouble() }
            sum
        }
    }

    /** Irwin–Hall divided by [n]: Bates, a smooth bell on `[0, 1)`. */
    public fun bates(
        n: Int,
        source: RandomSource = lcg(),
    ): () -> Double {
        require(n > 0) { "n must be positive, was $n" }
        val hall = irwinHall(n, source)
        return { hall() / n }
    }

    private fun toInt32(value: Double): Int = (value.toLong() and UINT32_MASK).toInt()
}
