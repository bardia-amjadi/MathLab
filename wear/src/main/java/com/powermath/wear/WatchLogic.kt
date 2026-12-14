package com.powermath.wear

import com.powermath.editor.Editor
import com.powermath.editor.EditorState
import com.powermath.editor.Pretty
import com.powermath.math.AngleMode
import com.powermath.math.CalcSettings
import com.powermath.math.Calculator
import com.powermath.math.FormatSettings
import com.powermath.math.MathError
import com.powermath.math.Outcome
import com.powermath.math.OutcomeKind
import com.powermath.math.ResultMode
import com.powermath.math.Workspace

/** Everything a watch key can do. Pure Kotlin: no Android or Compose here, so it can be unit tested. */
sealed interface Act {
    data class Insert(val text: String) : Act
    /** Wraps the current expression, e.g. prefix "simplify(", and evaluates it. */
    data class Wrap(val prefix: String) : Act
    data object Backspace : Act
    data object ClearEntry : Act
    data object ClearAll : Act
    data object Left : Act
    data object Right : Act
    data object Negate : Act
    data object Fraction : Act
    data object Equals : Act
    data object ToggleAngle : Act
    data object ToggleMode : Act
}

sealed interface ResultUi {
    data object None : ResultUi
    data class Ok(val input: String, val outcome: Outcome) : ResultUi
    data class Err(val input: String, val message: String) : ResultUi
}

data class CalcUi(
    val editor: EditorState = EditorState(),
    val result: ResultUi = ResultUi.None,
    val justEvaluated: Boolean = false,
    val angle: AngleMode = AngleMode.DEG,
    val mode: ResultMode = ResultMode.EXACT
) {
    val calcSettings: CalcSettings get() = CalcSettings(angle, FormatSettings(mode))
}

/** What the top part of the screen shows. */
data class DisplayModel(
    val expression: String,
    val main: String,
    val isError: Boolean,
    val isPreview: Boolean,
    val hasDetails: Boolean
)

object WatchLogic {

    /** Applies one key press. Equals and Wrap evaluate, which can take a while: call those off the main thread. */
    fun apply(s: CalcUi, ws: Workspace, a: Act): CalcUi = when (a) {
        is Act.Insert -> insert(s, a.text)
        is Act.Wrap ->
            if (s.editor.text.isBlank()) insert(s, a.prefix)
            else evaluate(s.copy(editor = EditorState.of(a.prefix + s.editor.text.trim() + ")"), justEvaluated = false), ws)
        Act.Backspace -> edited(s, Editor.backspace(s.editor))
        Act.ClearEntry -> edited(s, Editor.clearEntry(s.editor))
        Act.ClearAll -> s.copy(editor = Editor.clearAll(), result = ResultUi.None, justEvaluated = false)
        Act.Left -> s.copy(editor = Editor.left(s.editor), justEvaluated = false)
        Act.Right -> s.copy(editor = Editor.right(s.editor), justEvaluated = false)
        Act.Negate -> edited(s, Editor.negate(s.editor))
        Act.Fraction -> edited(s, Editor.fraction(s.editor))
        Act.Equals -> evaluate(s, ws)
        Act.ToggleAngle -> s.copy(angle = if (s.angle == AngleMode.DEG) AngleMode.RAD else AngleMode.DEG)
        Act.ToggleMode -> s.copy(mode = nextMode(s.mode))
    }

    fun nextMode(m: ResultMode): ResultMode = when (m) {
        ResultMode.EXACT -> ResultMode.DECIMAL
        ResultMode.DECIMAL -> ResultMode.SCIENTIFIC
        ResultMode.SCIENTIFIC -> ResultMode.EXACT
    }

    private fun edited(s: CalcUi, e: EditorState) = s.copy(editor = e, result = ResultUi.None, justEvaluated = false)

    /** After a numeric result, an operator continues from "ans" and anything else starts a new calculation. */
    fun insert(s: CalcUi, text: String): CalcUi {
        var base = s.editor
        if (s.justEvaluated) {
            val first = text.firstOrNull()
            base = if (first != null && first in "+-*/^%") EditorState.of("ans") else Editor.clearAll()
        }
        return s.copy(editor = Editor.insert(base, text), result = ResultUi.None, justEvaluated = false)
    }

    fun evaluate(s: CalcUi, ws: Workspace): CalcUi {
        val input = s.editor.text.trim()
        if (input.isEmpty()) return s
        return try {
            val out = Calculator.process(input, ws, s.calcSettings)
            s.copy(result = ResultUi.Ok(input, out), justEvaluated = out.kind == OutcomeKind.VALUE)
        } catch (e: MathError) {
            s.copy(result = ResultUi.Err(input, e.message ?: "Error"), justEvaluated = false)
        } catch (e: StackOverflowError) {
            s.copy(result = ResultUi.Err(input, "The expression is too complex"), justEvaluated = false)
        } catch (e: Exception) {
            s.copy(result = ResultUi.Err(input, "Unexpected problem: ${e.message}"), justEvaluated = false)
        }
    }

    /** Live preview of a side-effect-free numeric expression, or null. */
    fun preview(s: CalcUi, ws: Workspace): String? = try {
        Calculator.preview(s.editor.text, ws, s.calcSettings)
    } catch (e: Exception) {
        null
    }

    fun resultLines(r: ResultUi.Ok, mode: ResultMode): List<String> = try {
        r.outcome.render(FormatSettings(mode))
    } catch (e: Exception) {
        listOf("Result cannot be shown")
    }

    fun display(s: CalcUi, preview: String?, busy: Boolean): DisplayModel {
        val expr = editorDisplay(s.editor)
        return when (val r = s.result) {
            is ResultUi.Ok -> {
                val lines = resultLines(r, s.mode)
                DisplayModel(expr, if (busy) "…" else (lines.firstOrNull() ?: ""), false, false,
                    hasDetails = lines.size > 1 || r.outcome.steps.isNotEmpty())
            }
            is ResultUi.Err -> DisplayModel(expr, if (busy) "…" else r.message, true, false, hasDetails = true)
            ResultUi.None -> DisplayModel(expr, if (busy) "…" else (preview ?: ""), false, true, hasDetails = false)
        }
    }

    /** The expression with a cursor bar, prettified, and cut to a window around the cursor. */
    fun editorDisplay(e: EditorState, max: Int = 26): String {
        val c = e.cursor.coerceIn(0, e.text.length)
        val before = Pretty.format(e.text.substring(0, c))
        val after = Pretty.format(e.text.substring(c))
        val full = before + "│" + after
        if (full.length <= max) return full
        var start = (before.length - (max * 2) / 3).coerceAtLeast(0)
        val end = (start + max).coerceAtMost(full.length)
        start = (end - max).coerceAtLeast(0)
        return (if (start > 0) "…" else "") + full.substring(start, end) + (if (end < full.length) "…" else "")
    }
}
