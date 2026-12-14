package com.powermath.wear

enum class KeyKind { NUM, OP, FN, ACT, EQ }

/** [label] is null for the two mode keys, whose text shows the current setting. */
data class WKey(val label: String?, val act: Act, val kind: KeyKind)

/** One long scrolling keypad: numbers first, then functions, algebra and calculus, then settings. */
object WatchKeys {
    private fun n(d: String) = WKey(d, Act.Insert(d), KeyKind.NUM)
    private fun op(label: String, text: String) = WKey(label, Act.Insert(text), KeyKind.OP)
    private fun fn(label: String, text: String = label) = WKey(label, Act.Insert(text), KeyKind.FN)
    private fun act(label: String, a: Act) = WKey(label, a, KeyKind.ACT)
    private val equals = WKey("=", Act.Equals, KeyKind.EQ)

    val rows: List<List<WKey>> = listOf(
        // numbers
        listOf(act("AC", Act.ClearAll), act("⌫", Act.Backspace), fn("(", "("), fn(")", ")")),
        listOf(n("7"), n("8"), n("9"), op("÷", "/")),
        listOf(n("4"), n("5"), n("6"), op("×", "*")),
        listOf(n("1"), n("2"), n("3"), op("−", "-")),
        listOf(n("0"), n("."), fn("ans"), op("+", "+")),
        listOf(act("◀", Act.Left), act("▶", Act.Right), act("(−)", Act.Negate), equals),
        // functions
        listOf(fn("√", "sqrt("), fn("x²", "^2"), op("xʸ", "^"), WKey("a⁄b", Act.Fraction, KeyKind.OP)),
        listOf(fn("π", "pi"), fn("e"), op("%", "%"), fn("n!", "!")),
        listOf(fn("sin", "sin("), fn("cos", "cos("), fn("tan", "tan("), fn("ln", "ln(")),
        listOf(fn("log", "log("), fn("eˣ", "exp("), fn("|x|", "abs("), fn("1/x", "^(-1)")),
        listOf(fn("sin⁻¹", "asin("), fn("cos⁻¹", "acos("), fn("tan⁻¹", "atan("), fn("±", "±")),
        listOf(fn("ⁿ√", "root("), fn("10ˣ", "10^"), fn("⌊x⌋", "floor("), fn("⌈x⌉", "ceil(")),
        listOf(fn("mean", "mean("), fn("min", "min("), fn("max", "max("), act("CE", Act.ClearEntry)),
        // algebra
        listOf(fn("x"), fn("y"), fn("z"), fn(",", ",")),
        listOf(fn("=", "="), fn("<", "<"), fn(">", ">"), fn("≠", "!=")),
        listOf(fn("≤", "<="), fn("≥", ">="), fn(":=", ":="), fn(";", ";")),
        listOf(fn("solve", "solve("), WKey("simplify", Act.Wrap("simplify("), KeyKind.FN)),
        listOf(WKey("expand", Act.Wrap("expand("), KeyKind.FN), WKey("factor", Act.Wrap("factor("), KeyKind.FN)),
        listOf(fn("a"), fn("b"), fn("c"), fn("f")),
        // calculus and numbers
        listOf(fn("d/dx", "diff("), fn("∫", "integrate("), fn("quad", "quad("), fn("Δ", "delta(")),
        listOf(fn("prime?", "isprime("), fn("factors", "pfactor(")),
        listOf(fn("gcd", "gcd("), fn("lcm", "lcm("), fn("mod", "mod("), fn("fact", "fact(")),
        listOf(fn("nCr", "ncr("), fn("nPr", "npr("), fn("sinh", "sinh("), fn("cosh", "cosh(")),
        // settings
        listOf(WKey(null, Act.ToggleAngle, KeyKind.ACT), WKey(null, Act.ToggleMode, KeyKind.ACT))
    )
}
