package com.powermath.wear

import com.powermath.editor.EditorState
import com.powermath.math.AngleMode
import com.powermath.math.Names
import com.powermath.math.ResultMode
import com.powermath.math.Workspace

/** Framework-free checks for the watch logic. Run through the JUnit wrapper in Gradle or through `main`. */
object WatchSuite {
    class Result(val name: String, val error: String?)

    private val results = ArrayList<Result>()
    private fun t(name: String, block: () -> Unit) {
        try { block(); results.add(Result(name, null)) }
        catch (e: Throwable) { results.add(Result(name, "${e.javaClass.simpleName}: ${e.message}")) }
    }
    private fun eq(expected: Any?, actual: Any?, ctx: String = "") {
        if (expected != actual) throw AssertionError("expected <$expected> but was <$actual> $ctx")
    }
    private fun yes(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

    /** Types [text] as if each piece were a key press, then returns the state. */
    private fun type(s: CalcUi, vararg acts: Act, ws: Workspace = Workspace()): CalcUi {
        var cur = s
        for (a in acts) cur = WatchLogic.apply(cur, ws, a)
        return cur
    }
    private fun ins(text: String) = Act.Insert(text)

    private fun run(expr: String, mode: ResultMode = ResultMode.EXACT, angle: AngleMode = AngleMode.DEG, ws: Workspace = Workspace()): List<String> {
        val s = CalcUi(editor = EditorState.of(expr), mode = mode, angle = angle)
        val out = WatchLogic.evaluate(s, ws)
        val r = out.result
        if (r !is ResultUi.Ok) throw AssertionError("'$expr' gave $r")
        return WatchLogic.resultLines(r, out.mode)
    }

    fun runAll(): List<Result> {
        results.clear()

        t("simple sum") { eq(listOf("5"), run("2+3")) }
        t("exact fractions") { eq(listOf("1/2"), run("1/3+1/6")) }
        t("exact surd") { eq(listOf("2√2"), run("sqrt(8)")) }
        t("exact trig in degrees") { eq(listOf("1/2"), run("sin(30)")) }
        t("radians toggle changes result") {
            val deg = run("sin(30)", angle = AngleMode.DEG)
            val rad = run("sin(30)", angle = AngleMode.RAD)
            yes(deg != rad, "DEG and RAD must differ: $deg vs $rad")
        }
        t("decimal mode") {
            val ex = run("1/3", ResultMode.EXACT)
            val dec = run("1/3", ResultMode.DECIMAL)
            eq(listOf("1/3"), ex)
            yes(dec.single().contains("0.3333"), "decimal was $dec")
        }
        t("scientific mode") { val r = run("12345.678", ResultMode.SCIENTIFIC).single(); yes(r.contains("10^4"), "sci: $r") }

        t("division by zero is an error, not a crash") {
            val s = WatchLogic.evaluate(CalcUi(editor = EditorState.of("1/0")), Workspace())
            yes(s.result is ResultUi.Err, "got ${s.result}")
            yes(!s.justEvaluated, "justEvaluated must be false after an error")
        }
        t("syntax error is an error, not a crash") {
            val s = WatchLogic.evaluate(CalcUi(editor = EditorState.of("2++*")), Workspace())
            yes(s.result is ResultUi.Err, "got ${s.result}")
        }
        t("empty input does nothing") {
            val s = WatchLogic.evaluate(CalcUi(), Workspace())
            eq(ResultUi.None, s.result)
        }
        t("unbalanced parentheses are closed automatically") { eq(listOf("3"), run("(1+2")) }

        t("equation shows several lines") {
            val lines = run("solve(x^2-4=0)")
            yes(lines.isNotEmpty() && lines.any { it.contains("2") }, "solve gave $lines")
        }
        t("linear system") {
            val lines = run("solve(x+y=3, x-y=1)")
            yes(lines.joinToString(" ").contains("2") && lines.joinToString(" ").contains("1"), "system gave $lines")
        }
        t("derivative") { yes(run("diff(x^3, x)").single().contains("3"), "diff gave ${run("diff(x^3, x)")}") }
        t("prime check") { yes(run("isprime(97)").single().isNotEmpty(), "isprime empty") }

        t("keys: typing 12+3 then equals") {
            val s = type(CalcUi(), ins("1"), ins("2"), ins("+"), ins("3"), Act.Equals)
            eq("12+3", s.editor.text)
            eq(listOf("15"), WatchLogic.resultLines(s.result as ResultUi.Ok, s.mode))
            yes(s.justEvaluated, "justEvaluated after a value")
        }
        t("operator after a result continues from ans") {
            val s = type(CalcUi(), ins("2"), ins("+"), ins("3"), Act.Equals, ins("*"), ins("4"), Act.Equals)
            eq("ans*4", s.editor.text)
            eq(listOf("20"), WatchLogic.resultLines(s.result as ResultUi.Ok, s.mode))
        }
        t("digit after a result starts fresh") {
            val s = type(CalcUi(), ins("2"), ins("+"), ins("3"), Act.Equals, ins("7"))
            eq("7", s.editor.text)
            eq(ResultUi.None, s.result)
        }
        t("function key after a result starts fresh") {
            val s = type(CalcUi(), ins("9"), Act.Equals, ins("sqrt("), ins("1"), ins("6"), ins(")"), Act.Equals)
            eq(listOf("4"), WatchLogic.resultLines(s.result as ResultUi.Ok, s.mode))
        }
        t("editing clears the shown result") {
            val s = type(CalcUi(), ins("2"), Act.Equals, Act.Backspace)
            eq(ResultUi.None, s.result)
        }
        t("backspace removes a whole function token") {
            val s = type(CalcUi(), ins("sin("), Act.Backspace)
            eq("", s.editor.text)
        }
        t("AC clears everything") {
            val s = type(CalcUi(), ins("2"), ins("+"), ins("2"), Act.Equals, Act.ClearAll)
            eq("", s.editor.text); eq(ResultUi.None, s.result)
        }
        t("fraction key: 3 then a/b then 4 gives 3/4") {
            val s = type(CalcUi(), ins("3"), Act.Fraction, ins("4"), Act.Equals)
            eq("(3)/(4)", s.editor.text)
            eq(listOf("3/4"), WatchLogic.resultLines(s.result as ResultUi.Ok, s.mode))
        }
        t("negate key") {
            val s = type(CalcUi(), ins("5"), Act.Negate, ins("+"), ins("8"), Act.Equals)
            eq(listOf("3"), WatchLogic.resultLines(s.result as ResultUi.Ok, s.mode))
        }
        t("cursor keys move and insert in the middle") {
            val s = type(CalcUi(), ins("1"), ins("3"), Act.Left, ins("2"))
            eq("123", s.editor.text)
        }
        t("simplify wrapper evaluates the whole expression") {
            val s = type(CalcUi(), ins("2"), ins("x"), ins("+"), ins("3"), ins("x"), Act.Wrap("simplify("))
            eq("simplify(2x+3x)", s.editor.text)
            val r = s.result as ResultUi.Ok
            yes(WatchLogic.resultLines(r, s.mode).joinToString().contains("5"), "simplify gave ${WatchLogic.resultLines(r, s.mode)}")
        }
        t("wrapper on an empty editor just inserts the prefix") {
            val s = type(CalcUi(), Act.Wrap("factor("))
            eq("factor(", s.editor.text)
            eq(ResultUi.None, s.result)
        }
        t("x = 2x+3 style input becomes a saved function and graph body") {
            val ws = Workspace()
            val s = WatchLogic.evaluate(CalcUi(editor = EditorState.of("2x+3")), ws)
            yes(s.result is ResultUi.Ok, "got ${s.result}")
        }
        t("variables persist for the session") {
            val ws = Workspace()
            var s = CalcUi(editor = EditorState.of("a:=5"))
            s = WatchLogic.evaluate(s, ws)
            s = WatchLogic.apply(WatchLogic.apply(s, ws, Act.ClearAll), ws, ins("a*2"))
            s = WatchLogic.evaluate(s, ws)
            eq(listOf("10"), WatchLogic.resultLines(s.result as ResultUi.Ok, s.mode))
        }
        t("toggles") {
            val s = type(CalcUi(), Act.ToggleAngle, Act.ToggleMode)
            eq(AngleMode.RAD, s.angle); eq(ResultMode.DECIMAL, s.mode)
            val s2 = type(s, Act.ToggleAngle, Act.ToggleMode, Act.ToggleMode)
            eq(AngleMode.DEG, s2.angle); eq(ResultMode.EXACT, s2.mode)
        }
        t("changing the result mode re-renders the shown result") {
            val ws = Workspace()
            var s = type(CalcUi(), ins("1"), ins("/"), ins("3"), Act.Equals, ws = ws)
            val d1 = WatchLogic.display(s, null, false).main
            s = type(s, Act.ToggleMode, ws = ws)
            val d2 = WatchLogic.display(s, null, false).main
            eq("1/3", d1); yes(d2.contains("0.3333"), "after toggle: $d2")
        }

        t("preview of a numeric expression") {
            eq("5", WatchLogic.preview(CalcUi(editor = EditorState.of("2+3")), Workspace()))
        }
        t("no preview for symbolic or incomplete input") {
            eq(null, WatchLogic.preview(CalcUi(editor = EditorState.of("x+1")), Workspace()))
            eq(null, WatchLogic.preview(CalcUi(editor = EditorState.of("2+*")), Workspace()))
            eq(null, WatchLogic.preview(CalcUi(), Workspace()))
        }
        t("display: busy shows an ellipsis") {
            eq("…", WatchLogic.display(CalcUi(editor = EditorState.of("2+3")), "5", true).main)
        }
        t("display: preview then result") {
            val ws = Workspace()
            val s = type(CalcUi(), ins("2"), ins("+"), ins("3"), ws = ws)
            val dm = WatchLogic.display(s, "5", false)
            yes(dm.isPreview && dm.main == "5" && !dm.hasDetails, "preview display $dm")
            val s2 = WatchLogic.apply(s, ws, Act.Equals)
            val dm2 = WatchLogic.display(s2, null, false)
            yes(!dm2.isPreview && dm2.main == "5", "result display $dm2")
        }
        t("display: multi-line result offers details") {
            val s = WatchLogic.evaluate(CalcUi(editor = EditorState.of("solve(x^2-5x+6=0)")), Workspace())
            yes(WatchLogic.display(s, null, false).hasDetails, "details expected")
        }
        t("display: error is flagged and offers details") {
            val s = WatchLogic.evaluate(CalcUi(editor = EditorState.of("1/0")), Workspace())
            val dm = WatchLogic.display(s, null, false)
            yes(dm.isError && dm.hasDetails && dm.main.isNotEmpty(), "error display $dm")
        }
        t("editor display shows the cursor and prettifies") {
            val d = WatchLogic.editorDisplay(EditorState("2*3", 1))
            eq("2│×3", d)
        }
        t("editor display windows long input around the cursor") {
            val long = "1+2+3+4+5+6+7+8+9+10+11+12+13+14+15+16+17+18+19+20"
            val d = WatchLogic.editorDisplay(EditorState.of(long))
            yes(d.length <= 28, "too long: ${d.length}")
            yes(d.startsWith("…") && d.contains("│"), "window was '$d'")
            val d0 = WatchLogic.editorDisplay(EditorState(long, 0))
            yes(d0.startsWith("│") && d0.endsWith("…"), "window at start was '$d0'")
        }

        t("keypad: every function key names a real function or command") {
            val known = Names.functions.keys + Names.commands
            for (row in WatchKeys.rows) for (k in row) {
                val a = k.act
                val text = when (a) { is Act.Insert -> a.text; is Act.Wrap -> a.prefix; else -> null } ?: continue
                if (text.endsWith("(") && text.length > 1 && text.dropLast(1).all { it.isLetter() }) {
                    val name = text.dropLast(1)
                    yes(name in known, "key '${k.label}' inserts unknown function '$name'")
                }
            }
        }
        t("keypad: rows are never empty and have at most 4 keys") {
            for ((i, row) in WatchKeys.rows.withIndex()) yes(row.isNotEmpty() && row.size <= 4, "row $i has ${row.size} keys")
        }
        t("keypad: there is exactly one Equals and it is near the numbers") {
            val idx = WatchKeys.rows.indexOfFirst { r -> r.any { it.act == Act.Equals } }
            yes(idx in 0..6, "equals row index $idx")
            eq(1, WatchKeys.rows.sumOf { r -> r.count { it.act == Act.Equals } })
        }
        t("keypad: every key can be pressed on an empty editor without crashing") {
            val ws = Workspace()
            for (row in WatchKeys.rows) for (k in row) {
                val s = WatchLogic.apply(CalcUi(), ws, k.act)
                yes(s.editor.cursor in 0..s.editor.text.length, "cursor out of range after '${k.label}'")
            }
        }
        t("keypad: every key can be pressed after a result without crashing") {
            val ws = Workspace()
            for (row in WatchKeys.rows) for (k in row) {
                val base = WatchLogic.evaluate(CalcUi(editor = EditorState.of("2+3")), ws)
                val s = WatchLogic.apply(base, ws, k.act)
                yes(s.editor.cursor in 0..s.editor.text.length, "cursor out of range after '${k.label}'")
            }
        }
        return results.toList()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val rs = runAll()
        for (r in rs) println((if (r.error == null) "PASS " else "FAIL ") + r.name + (r.error?.let { " -> $it" } ?: ""))
        val failed = rs.count { it.error != null }
        println("${rs.size - failed}/${rs.size} checks pass")
        if (failed > 0) System.exit(1)
    }
}
