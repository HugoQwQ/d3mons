package io.hugouwu.d3mons.shape

/** Factories for every generator in this module. */
public object Shapes {
    public fun <T> line(data: List<T>): Line<T> =
        Line(data, x = null, y = null, defined = null, curve = Curves.linear)

    public fun <T> area(data: List<T>): Area<T> =
        Area(
            data,
            x0 = null,
            x1 = null,
            y0 = null,
            y1 = null,
            defined = null,
            curve = Curves.linear,
        )

    public fun arc(): Arc = Arc()

    public fun <T> pie(data: List<T>): Pie<T> =
        Pie(
            data,
            value = { error("pie has no value accessor; call .value { }") },
            sortValues = DescendingValues,
            startAngle = 0.0,
            endAngle = TAU,
            padAngle = 0.0,
        )

    public fun symbol(
        type: SymbolType = Symbols.circle,
        size: Double = 64.0,
    ): Symbol = Symbol(type, size)

    public fun <T, K> stack(
        keys: List<K>,
        value: (T, K) -> Double,
    ): Stack<T, K> = Stack(keys, value, StackOrder.None, StackOffset.None)
}
