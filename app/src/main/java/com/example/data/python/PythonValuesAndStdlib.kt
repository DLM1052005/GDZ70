package com.example.data.python

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh
import kotlin.random.Random

class PythonRuntimeException(message: String) : RuntimeException(message)
class PyReturnSignal(val value: PyValue) : Throwable(null, null, false, false)
class PyBreakSignal : Throwable(null, null, false, false)
class PyContinueSignal : Throwable(null, null, false, false)

sealed class PyValue

data object PyNone : PyValue()
data class PyBool(val value: Boolean) : PyValue()
data class PyInt(val value: Long) : PyValue()
data class PyFloat(val value: Double) : PyValue()
data class PyString(val value: String) : PyValue()
class PyList(val items: MutableList<PyValue> = mutableListOf()) : PyValue()
class PyTuple(val items: List<PyValue>) : PyValue()
class PyDict(val map: LinkedHashMap<PyValue, PyValue> = LinkedHashMap()) : PyValue()
class PySet(val items: LinkedHashSet<PyValue> = LinkedHashSet()) : PyValue()
class PyArray(val data: DoubleArray) : PyValue()
class PyArray2D(val rows: Int, val cols: Int, val rowsData: Array<DoubleArray>) : PyValue()

fun interface PyCallableFn {
    fun call(posArgs: List<PyValue>, kwArgs: Map<String, PyValue>): PyValue
}

class PyCallable(
    val name: String,
    val fn: PyCallableFn
) : PyValue() {
    operator fun invoke(posArgs: List<PyValue> = emptyList(), kwArgs: Map<String, PyValue> = emptyMap()): PyValue {
        return fn.call(posArgs, kwArgs)
    }
}

class PyModule(
    val name: String,
    val attrs: MutableMap<String, PyValue> = LinkedHashMap()
) : PyValue()

open class PyObject(
    val typeName: String,
    val attrs: MutableMap<String, PyValue> = LinkedHashMap(),
    val onSubscriptGet: ((PyValue) -> PyValue)? = null
) : PyValue()

class PyScope(val parent: PyScope? = null) {
    private val vars = LinkedHashMap<String, PyValue>()

    fun getOrNull(name: String): PyValue? {
        if (vars.containsKey(name)) return vars[name]
        return parent?.getOrNull(name)
    }

    fun setLocal(name: String, value: PyValue) {
        vars[name] = value
    }

    fun setAssign(name: String, value: PyValue) {
        // Standard Python local-first assignment
        vars[name] = value
    }

    fun allLocalKeys(): Set<String> = vars.keys
}

object PyStdlib {

    fun isTruthy(v: PyValue): Boolean = when (v) {
        PyNone -> false
        is PyBool -> v.value
        is PyInt -> v.value != 0L
        is PyFloat -> v.value != 0.0 && !v.value.isNaN()
        is PyString -> v.value.isNotEmpty()
        is PyList -> v.items.isNotEmpty()
        is PyTuple -> v.items.isNotEmpty()
        is PyDict -> v.map.isNotEmpty()
        is PySet -> v.items.isNotEmpty()
        is PyArray -> v.data.any { it != 0.0 }
        is PyArray2D -> v.rows > 0 && v.cols > 0 && v.rowsData.any { r -> r.any { it != 0.0 } }
        else -> true
    }

    fun asDouble(v: PyValue): Double = when (v) {
        is PyInt -> v.value.toDouble()
        is PyFloat -> v.value
        is PyBool -> if (v.value) 1.0 else 0.0
        is PyString -> v.value.trim().toDoubleOrNull()
            ?: throw PythonRuntimeException("Нельзя преобразовать строку '${v.value}' в число")
        else -> throw PythonRuntimeException("Ожидалось число вместо ${typeName(v)}")
    }

    fun asLong(v: PyValue): Long = when (v) {
        is PyInt -> v.value
        is PyFloat -> v.value.toLong()
        is PyBool -> if (v.value) 1L else 0L
        is PyString -> v.value.trim().toLongOrNull()
            ?: throw PythonRuntimeException("Нельзя преобразовать '${v.value}' в int")
        else -> throw PythonRuntimeException("Ожидалось целое число вместо ${typeName(v)}")
    }

    fun asInt(v: PyValue): Int = asLong(v).toInt()

    fun asIterable(v: PyValue): List<PyValue> = when (v) {
        is PyList -> v.items.toList()
        is PyTuple -> v.items
        is PySet -> v.items.toList()
        is PyDict -> v.map.keys.toList()
        is PyArray -> v.data.map { PyFloat(it) }
        is PyArray2D -> v.rowsData.map { PyArray(it.copyOf()) }
        is PyString -> v.value.map { PyString(it.toString()) }
        else -> throw PythonRuntimeException("Объект типа ${typeName(v)} не является итерируемым")
    }

    fun asDoubleArray(v: PyValue): DoubleArray = when (v) {
        is PyArray -> v.data.copyOf()
        is PyArray2D -> {
            val flat = DoubleArray(v.rows * v.cols)
            var idx = 0
            for (r in v.rowsData) {
                for (x in r) flat[idx++] = x
            }
            flat
        }
        is PyList -> DoubleArray(v.items.size) { i -> asDouble(v.items[i]) }
        is PyTuple -> DoubleArray(v.items.size) { i -> asDouble(v.items[i]) }
        is PyInt, is PyFloat, is PyBool -> doubleArrayOf(asDouble(v))
        else -> throw PythonRuntimeException("Ожидался массив чисел вместо ${typeName(v)}")
    }

    fun tryBuildArray2D(v: PyValue): PyArray2D? {
        if (v is PyArray2D) {
            return PyArray2D(v.rows, v.cols, Array(v.rows) { r -> v.rowsData[r].copyOf() })
        }
        val outer = when (v) {
            is PyList -> v.items
            is PyTuple -> v.items
            else -> return null
        }
        if (outer.isEmpty()) return null
        val firstIsSeq = outer.first() is PyList || outer.first() is PyTuple || outer.first() is PyArray
        if (!firstIsSeq) return null
        val convertedRows = outer.map { rowVal -> asDoubleArray(rowVal) }
        val maxCols = convertedRows.maxOfOrNull { it.size } ?: 0
        if (maxCols == 0) return null
        val rowsArr = Array(convertedRows.size) { r ->
            val src = convertedRows[r]
            if (src.size == maxCols) src else DoubleArray(maxCols) { c -> src.getOrElse(c) { 0.0 } }
        }
        return PyArray2D(rowsArr.size, maxCols, rowsArr)
    }

    fun asStringList(v: PyValue): List<String> = asIterable(v).map { reprString(it) }

    fun typeName(v: PyValue): String = when (v) {
        PyNone -> "NoneType"
        is PyBool -> "bool"
        is PyInt -> "int"
        is PyFloat -> "float"
        is PyString -> "str"
        is PyList -> "list"
        is PyTuple -> "tuple"
        is PyDict -> "dict"
        is PySet -> "set"
        is PyArray, is PyArray2D -> "ndarray"
        is PyCallable -> "function"
        is PyModule -> "module"
        is PyObject -> v.typeName
    }

    fun reprString(v: PyValue): String = when (v) {
        PyNone -> "None"
        is PyBool -> if (v.value) "True" else "False"
        is PyInt -> v.value.toString()
        is PyFloat -> {
            if (v.value.isNaN()) "nan"
            else if (v.value.isInfinite()) if (v.value > 0) "inf" else "-inf"
            else {
                val asLong = v.value.toLong()
                if (v.value == asLong.toDouble() && abs(v.value) < 1e15) "${asLong}.0"
                else v.value.toString()
            }
        }
        is PyString -> v.value
        is PyList -> v.items.joinToString(", ", "[", "]") { quotedRepr(it) }
        is PyTuple -> if (v.items.size == 1) "(${quotedRepr(v.items[0])},)" else v.items.joinToString(", ", "(", ")") { quotedRepr(it) }
        is PyDict -> v.map.entries.joinToString(", ", "{", "}") { "${quotedRepr(it.key)}: ${quotedRepr(it.value)}" }
        is PySet -> if (v.items.isEmpty()) "set()" else v.items.joinToString(", ", "{", "}") { quotedRepr(it) }
        is PyArray -> v.data.joinToString(", ", "array([", "])") {
            if (it == it.toLong().toDouble() && abs(it) < 1e12) "${it.toLong()}." else "%.4g".format(Locale.US, it)
        }
        is PyArray2D -> {
            val rowStrs = v.rowsData.joinToString(",\n       ") { row ->
                row.joinToString(", ", "[", "]") {
                    if (it == it.toLong().toDouble() && abs(it) < 1e12) "${it.toLong()}." else "%.4g".format(Locale.US, it)
                }
            }
            "array([$rowStrs])"
        }
        is PyCallable -> "<function ${v.name}>"
        is PyModule -> "<module '${v.name}'>"
        is PyObject -> "<${v.typeName}>"
    }

    private fun quotedRepr(v: PyValue): String = when (v) {
        is PyString -> "'${v.value}'"
        else -> reprString(v)
    }

    fun equalsPy(a: PyValue, b: PyValue): Boolean = when {
        a is PyNone && b is PyNone -> true
        (a is PyInt || a is PyFloat || a is PyBool) && (b is PyInt || b is PyFloat || b is PyBool) ->
            asDouble(a) == asDouble(b)
        a is PyString && b is PyString -> a.value == b.value
        a is PyTuple && b is PyTuple -> a.items.size == b.items.size && a.items.indices.all { equalsPy(a.items[it], b.items[it]) }
        a is PyList && b is PyList -> a.items.size == b.items.size && a.items.indices.all { equalsPy(a.items[it], b.items[it]) }
        else -> a == b
    }

    fun containsPy(item: PyValue, container: PyValue): Boolean = when (container) {
        is PyString -> item is PyString && container.value.contains(item.value)
        is PyList -> container.items.any { equalsPy(it, item) }
        is PyTuple -> container.items.any { equalsPy(it, item) }
        is PySet -> container.items.any { equalsPy(it, item) }
        is PyDict -> container.map.keys.any { equalsPy(it, item) }
        is PyArray -> {
            val d = asDouble(item)
            container.data.any { it == d }
        }
        else -> false
    }

    fun applyUnary(op: String, v: PyValue): PyValue {
        if (op == "not") return PyBool(!isTruthy(v))
        if (v is PyArray) {
            return when (op) {
                "-" -> PyArray(DoubleArray(v.data.size) { -v.data[it] })
                "+" -> PyArray(v.data.copyOf())
                else -> throw PythonRuntimeException("Операция '$op' не поддерживается для массива")
            }
        }
        if (v is PyArray2D) {
            return when (op) {
                "-" -> PyArray2D(v.rows, v.cols, Array(v.rows) { r -> DoubleArray(v.cols) { c -> -v.rowsData[r][c] } })
                "+" -> PyArray2D(v.rows, v.cols, Array(v.rows) { r -> v.rowsData[r].copyOf() })
                else -> throw PythonRuntimeException("Операция '$op' не поддерживается для 2D массива")
            }
        }
        return when (op) {
            "-" -> if (v is PyInt) PyInt(-v.value) else PyFloat(-asDouble(v))
            "+" -> if (v is PyInt) v else PyFloat(asDouble(v))
            "~" -> PyInt(asLong(v).inv())
            else -> throw PythonRuntimeException("Неизвестный унарный оператор $op")
        }
    }

    fun applyBinary(left: PyValue, op: String, right: PyValue): PyValue {
        // Matrix multiplication '@' or vectorized 2D / 1D array operations
        if (left is PyArray2D || right is PyArray2D) {
            return applyArray2DBinary(left, op, right)
        }
        if (left is PyArray || right is PyArray) {
            return applyArrayBinary(left, op, right)
        }

        // String operations
        if (left is PyString) {
            when (op) {
                "+" -> return PyString(left.value + reprString(right))
                "*" -> return PyString(left.value.repeat(asInt(right).coerceIn(0, 5000)))
                "%" -> {
                    val argList = if (right is PyTuple) right.items else listOf(right)
                    return PyString(formatPrintfPercent(left.value, argList))
                }
            }
        }
        if (right is PyString && op == "*") {
            return PyString(right.value.repeat(asInt(left).coerceIn(0, 5000)))
        }

        // List / Tuple concatenation & repetition
        if (left is PyList && right is PyList && op == "+") {
            return PyList((left.items + right.items).toMutableList())
        }
        if (left is PyTuple && right is PyTuple && op == "+") {
            return PyTuple(left.items + right.items)
        }
        if (left is PyList && op == "*") {
            val count = asInt(right).coerceIn(0, 10000)
            val res = mutableListOf<PyValue>()
            repeat(count) { res.addAll(left.items) }
            return PyList(res)
        }
        if (right is PyList && op == "*") {
            val count = asInt(left).coerceIn(0, 10000)
            val res = mutableListOf<PyValue>()
            repeat(count) { res.addAll(right.items) }
            return PyList(res)
        }

        // Numeric arithmetic
        val bothInt = (left is PyInt || left is PyBool) && (right is PyInt || right is PyBool)
        if (bothInt && op != "/") {
            val a = asLong(left)
            val b = asLong(right)
            return when (op) {
                "+" -> PyInt(a + b)
                "-" -> PyInt(a - b)
                "*" -> PyInt(a * b)
                "//" -> {
                    if (b == 0L) throw PythonRuntimeException("Деление на ноль")
                    PyInt(Math.floorDiv(a, b))
                }
                "%" -> {
                    if (b == 0L) throw PythonRuntimeException("Деление на ноль")
                    PyInt(Math.floorMod(a, b))
                }
                "**" -> {
                    if (b >= 0L && b <= 60L) {
                        val p = a.toDouble().pow(b.toDouble())
                        if (abs(p) < Long.MAX_VALUE / 2.0) PyInt(p.toLong()) else PyFloat(p)
                    } else {
                        PyFloat(a.toDouble().pow(b.toDouble()))
                    }
                }
                "&" -> PyInt(a and b)
                "|" -> PyInt(a or b)
                "^" -> PyInt(a xor b)
                else -> throw PythonRuntimeException("Неподдерживаемый оператор $op")
            }
        }

        val a = asDouble(left)
        val b = asDouble(right)
        return when (op) {
            "+" -> PyFloat(a + b)
            "-" -> PyFloat(a - b)
            "*" -> PyFloat(a * b)
            "/" -> {
                if (b == 0.0) PyFloat(if (a == 0.0) Double.NaN else if (a > 0) Double.POSITIVE_INFINITY else Double.NEGATIVE_INFINITY)
                else PyFloat(a / b)
            }
            "//" -> {
                if (b == 0.0) throw PythonRuntimeException("Деление на ноль")
                PyFloat(floor(a / b))
            }
            "%" -> {
                if (b == 0.0) throw PythonRuntimeException("Деление на ноль")
                val r = a % b
                PyFloat(if (r != 0.0 && (r < 0) != (b < 0)) r + b else r)
            }
            "**" -> PyFloat(a.pow(b))
            else -> throw PythonRuntimeException("Оператор '$op' не поддерживается для ${typeName(left)} и ${typeName(right)}")
        }
    }

    private fun applyArrayBinary(left: PyValue, op: String, right: PyValue): PyValue {
        val lArr = if (left is PyArray) left.data else null
        val rArr = if (right is PyArray) right.data else null
        val lScalar = if (left !is PyArray) asDouble(left) else 0.0
        val rScalar = if (right !is PyArray) asDouble(right) else 0.0
        val size = when {
            lArr != null && rArr != null -> min(lArr.size, rArr.size)
            lArr != null -> lArr.size
            else -> rArr!!.size
        }
        val out = DoubleArray(size) { i ->
            val a = lArr?.get(i) ?: lScalar
            val b = rArr?.get(i) ?: rScalar
            when (op) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "/" -> if (b == 0.0) Double.NaN else a / b
                "//" -> if (b == 0.0) Double.NaN else floor(a / b)
                "%" -> if (b == 0.0) Double.NaN else a % b
                "**" -> a.pow(b)
                "==" -> if (a == b) 1.0 else 0.0
                "!=" -> if (a != b) 1.0 else 0.0
                "<" -> if (a < b) 1.0 else 0.0
                "<=" -> if (a <= b) 1.0 else 0.0
                ">" -> if (a > b) 1.0 else 0.0
                ">=" -> if (a >= b) 1.0 else 0.0
                else -> throw PythonRuntimeException("Операция '$op' не поддерживается для numpy.ndarray")
            }
        }
        return PyArray(out)
    }

    private fun applyScalarOp(a: Double, op: String, b: Double): Double = when (op) {
        "+" -> a + b
        "-" -> a - b
        "*" -> a * b
        "/" -> if (b == 0.0) Double.NaN else a / b
        "//" -> if (b == 0.0) Double.NaN else floor(a / b)
        "%" -> if (b == 0.0) Double.NaN else a % b
        "**" -> a.pow(b)
        "==" -> if (a == b) 1.0 else 0.0
        "!=" -> if (a != b) 1.0 else 0.0
        "<" -> if (a < b) 1.0 else 0.0
        "<=" -> if (a <= b) 1.0 else 0.0
        ">" -> if (a > b) 1.0 else 0.0
        ">=" -> if (a >= b) 1.0 else 0.0
        else -> throw PythonRuntimeException("Операция '$op' не поддерживается для 2D numpy.ndarray")
    }

    private fun applyArray2DBinary(left: PyValue, op: String, right: PyValue): PyValue {
        if (op == "@") {
            if (left is PyArray2D && right is PyArray2D) {
                val out = Array(left.rows) { r ->
                    DoubleArray(right.cols) { c ->
                        var s = 0.0
                        val kMax = min(left.cols, right.rows)
                        for (k in 0 until kMax) s += left.rowsData[r][k] * right.rowsData[k][c]
                        s
                    }
                }
                return PyArray2D(left.rows, right.cols, out)
            }
            if (left is PyArray2D && right is PyArray) {
                val out = DoubleArray(left.rows) { r ->
                    var s = 0.0
                    val kMax = min(left.cols, right.data.size)
                    for (k in 0 until kMax) s += left.rowsData[r][k] * right.data[k]
                    s
                }
                return PyArray(out)
            }
        }
        val ref = (left as? PyArray2D) ?: (right as PyArray2D)
        val rows = ref.rows
        val cols = ref.cols
        val out = Array(rows) { r ->
            DoubleArray(cols) { c ->
                val a = when (left) {
                    is PyArray2D -> left.rowsData[r % left.rows][c % left.cols]
                    is PyArray -> left.data[c % left.data.size]
                    else -> asDouble(left)
                }
                val b = when (right) {
                    is PyArray2D -> right.rowsData[r % right.rows][c % right.cols]
                    is PyArray -> right.data[c % right.data.size]
                    else -> asDouble(right)
                }
                applyScalarOp(a, op, b)
            }
        }
        return PyArray2D(rows, cols, out)
    }

    fun compareSingle(left: PyValue, op: String, right: PyValue): Boolean = when (op) {
        "==" -> equalsPy(left, right)
        "!=" -> !equalsPy(left, right)
        "is" -> left === right || (left is PyNone && right is PyNone) || (left is PyBool && right is PyBool && left.value == right.value)
        "is not" -> !compareSingle(left, "is", right)
        "in" -> containsPy(left, right)
        "not in" -> !containsPy(left, right)
        "<" -> compareOrder(left, right) < 0
        "<=" -> compareOrder(left, right) <= 0
        ">" -> compareOrder(left, right) > 0
        ">=" -> compareOrder(left, right) >= 0
        else -> false
    }

    private fun compareOrder(left: PyValue, right: PyValue): Int {
        if (left is PyString && right is PyString) return left.value.compareTo(right.value)
        return asDouble(left).compareTo(asDouble(right))
    }

    private fun formatPrintfPercent(fmt: String, args: List<PyValue>): String {
        if (args.isEmpty()) return fmt
        var out = fmt.replace("%%", "\u0000")
        for (arg in args) {
            val m = Regex("%([-+0 ]*)(\\d*)?(?:\\.(\\d+))?([dfsre])").find(out) ?: break
            val prec = m.groupValues[3].toIntOrNull()
            val conv = m.groupValues[4]
            val rep = when (conv) {
                "d" -> asLong(arg).toString()
                "f", "e" -> {
                    val p = prec ?: 2
                    String.format(Locale.US, "%.${p}$conv", asDouble(arg))
                }
                else -> reprString(arg)
            }
            out = out.replaceFirst(m.value, rep)
        }
        return out.replace("\u0000", "%")
    }

    fun formatFString(template: String, evalExpr: (String) -> PyValue): String {
        val sb = StringBuilder()
        var i = 0
        while (i < template.length) {
            val ch = template[i]
            if (ch == '{') {
                if (i + 1 < template.length && template[i + 1] == '{') {
                    sb.append('{')
                    i += 2
                    continue
                }
                var depth = 1
                var j = i + 1
                var specColon = -1
                while (j < template.length && depth > 0) {
                    val c = template[j]
                    if (c == '{') depth++
                    else if (c == '}') depth--
                    else if (c == ':' && depth == 1 && specColon == -1) specColon = j
                    j++
                }
                if (depth != 0) {
                    sb.append(ch)
                    i++
                    continue
                }
                val endBrace = j - 1
                val exprText = if (specColon != -1) {
                    template.substring(i + 1, specColon).trim()
                } else {
                    template.substring(i + 1, endBrace).trim()
                }
                val fmtSpec = if (specColon != -1) {
                    template.substring(specColon + 1, endBrace).trim()
                } else ""

                val value = evalExpr(exprText)
                sb.append(formatValueWithSpec(value, fmtSpec))
                i = endBrace + 1
            } else if (ch == '}' && i + 1 < template.length && template[i + 1] == '}') {
                sb.append('}')
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    fun formatValueWithSpec(value: PyValue, spec: String): String {
        if (spec.isBlank()) return reprString(value)
        val dotF = Regex(".*?\\.(\\d+)f").find(spec)
        if (dotF != null) {
            val decimals = dotF.groupValues[1].toIntOrNull()?.coerceIn(0, 12) ?: 2
            return String.format(Locale.US, "%.${decimals}f", asDouble(value))
        }
        val dotG = Regex(".*?\\.(\\d+)g").find(spec)
        if (dotG != null) {
            val digits = dotG.groupValues[1].toIntOrNull()?.coerceIn(1, 12) ?: 4
            return String.format(Locale.US, "%.${digits}g", asDouble(value))
        }
        val pct = Regex(".*?\\.(\\d+)%").find(spec)
        if (pct != null) {
            val decimals = pct.groupValues[1].toIntOrNull()?.coerceIn(0, 10) ?: 1
            return String.format(Locale.US, "%.${decimals}f%%", asDouble(value) * 100.0)
        }
        return reprString(value)
    }

    fun installBuiltins(globalScope: PyScope, stdoutLines: MutableList<String>) {
        globalScope.setLocal("len", PyCallable("len") { args, _ ->
            val v = args.firstOrNull() ?: throw PythonRuntimeException("len() требует аргумент")
            val sz = when (v) {
                is PyString -> v.value.length
                is PyList -> v.items.size
                is PyTuple -> v.items.size
                is PyDict -> v.map.size
                is PySet -> v.items.size
                is PyArray -> v.data.size
                is PyArray2D -> v.rows
                else -> throw PythonRuntimeException("Объект ${typeName(v)} не имеет длины")
            }
            PyInt(sz.toLong())
        })

        globalScope.setLocal("range", PyCallable("range") { args, _ ->
            val (start, stop, step) = when (args.size) {
                1 -> Triple(0L, asLong(args[0]), 1L)
                2 -> Triple(asLong(args[0]), asLong(args[1]), 1L)
                3 -> Triple(asLong(args[0]), asLong(args[1]), asLong(args[2]))
                else -> throw PythonRuntimeException("range() принимает 1..3 аргумента")
            }
            if (step == 0L) throw PythonRuntimeException("Шаг range() не может быть 0")
            val list = mutableListOf<PyValue>()
            var cur = start
            var guard = 0
            while (((step > 0 && cur < stop) || (step < 0 && cur > stop)) && guard < 100_000) {
                list.add(PyInt(cur))
                cur += step
                guard++
            }
            PyList(list)
        })

        globalScope.setLocal("abs", PyCallable("abs") { args, _ ->
            val v = args.firstOrNull() ?: throw PythonRuntimeException("abs() требует аргумент")
            when (v) {
                is PyInt -> PyInt(abs(v.value))
                is PyArray -> PyArray(DoubleArray(v.data.size) { abs(v.data[it]) })
                else -> PyFloat(abs(asDouble(v)))
            }
        })

        globalScope.setLocal("round", PyCallable("round") { args, _ ->
            val v = args.firstOrNull() ?: throw PythonRuntimeException("round() требует аргумент")
            val digits = args.getOrNull(1)?.let { asInt(it) }
            if (v is PyArray) {
                val factor = 10.0.pow((digits ?: 0).toDouble())
                PyArray(DoubleArray(v.data.size) { round(v.data[it] * factor) / factor })
            } else if (digits == null) {
                PyInt(round(asDouble(v)).toLong())
            } else {
                val factor = 10.0.pow(digits.toDouble())
                PyFloat(round(asDouble(v) * factor) / factor)
            }
        })

        globalScope.setLocal("pow", PyCallable("pow") { args, _ ->
            if (args.size < 2) throw PythonRuntimeException("pow() требует 2 аргумента")
            applyBinary(args[0], "**", args[1])
        })

        globalScope.setLocal("divmod", PyCallable("divmod") { args, _ ->
            val a = asLong(args[0])
            val b = asLong(args[1])
            PyTuple(listOf(PyInt(Math.floorDiv(a, b)), PyInt(Math.floorMod(a, b))))
        })

        globalScope.setLocal("sum", PyCallable("sum") { args, _ ->
            val items = asIterable(args[0])
            val startVal = args.getOrNull(1)
            if (items.all { it is PyInt || it is PyBool } && (startVal == null || startVal is PyInt)) {
                var s = startVal?.let { asLong(it) } ?: 0L
                for (it in items) s += asLong(it)
                PyInt(s)
            } else {
                var s = startVal?.let { asDouble(it) } ?: 0.0
                for (it in items) s += asDouble(it)
                PyFloat(s)
            }
        })

        globalScope.setLocal("min", PyCallable("min") { args, kw ->
            val seq = if (args.size == 1) asIterable(args[0]) else args
            if (seq.isEmpty()) throw PythonRuntimeException("min() на пустой последовательности")
            val keyFn = kw["key"] as? PyCallable
            var best = seq[0]
            var bestKey = keyFn?.invoke(listOf(best)) ?: best
            for (i in 1 until seq.size) {
                val cand = seq[i]
                val candKey = keyFn?.invoke(listOf(cand)) ?: cand
                if (compareSingle(candKey, "<", bestKey)) {
                    best = cand
                    bestKey = candKey
                }
            }
            best
        })

        globalScope.setLocal("max", PyCallable("max") { args, kw ->
            val seq = if (args.size == 1) asIterable(args[0]) else args
            if (seq.isEmpty()) throw PythonRuntimeException("max() на пустой последовательности")
            val keyFn = kw["key"] as? PyCallable
            var best = seq[0]
            var bestKey = keyFn?.invoke(listOf(best)) ?: best
            for (i in 1 until seq.size) {
                val cand = seq[i]
                val candKey = keyFn?.invoke(listOf(cand)) ?: cand
                if (compareSingle(candKey, ">", bestKey)) {
                    best = cand
                    bestKey = candKey
                }
            }
            best
        })

        globalScope.setLocal("int", PyCallable("int") { args, _ ->
            val v = args.firstOrNull() ?: return@PyCallable PyInt(0L)
            PyInt(asLong(v))
        })

        globalScope.setLocal("float", PyCallable("float") { args, _ ->
            val v = args.firstOrNull() ?: return@PyCallable PyFloat(0.0)
            PyFloat(asDouble(v))
        })

        globalScope.setLocal("str", PyCallable("str") { args, _ ->
            val v = args.firstOrNull() ?: return@PyCallable PyString("")
            PyString(reprString(v))
        })

        globalScope.setLocal("bool", PyCallable("bool") { args, _ ->
            PyBool(args.firstOrNull()?.let { isTruthy(it) } ?: false)
        })

        globalScope.setLocal("list", PyCallable("list") { args, _ ->
            if (args.isEmpty()) PyList() else PyList(asIterable(args[0]).toMutableList())
        })

        globalScope.setLocal("tuple", PyCallable("tuple") { args, _ ->
            if (args.isEmpty()) PyTuple(emptyList()) else PyTuple(asIterable(args[0]))
        })

        globalScope.setLocal("set", PyCallable("set") { args, _ ->
            if (args.isEmpty()) PySet() else PySet(LinkedHashSet(asIterable(args[0])))
        })

        globalScope.setLocal("dict", PyCallable("dict") { args, kw ->
            val map = LinkedHashMap<PyValue, PyValue>()
            if (args.isNotEmpty()) {
                val first = args[0]
                if (first is PyDict) map.putAll(first.map)
                else {
                    for (pair in asIterable(first)) {
                        val parts = asIterable(pair)
                        if (parts.size >= 2) map[parts[0]] = parts[1]
                    }
                }
            }
            for ((k, v) in kw) map[PyString(k)] = v
            PyDict(map)
        })

        globalScope.setLocal("enumerate", PyCallable("enumerate") { args, kw ->
            val items = asIterable(args[0])
            val start = (args.getOrNull(1) ?: kw["start"])?.let { asLong(it) } ?: 0L
            PyList(items.mapIndexed { idx, item -> PyTuple(listOf(PyInt(start + idx), item)) }.toMutableList())
        })

        globalScope.setLocal("zip", PyCallable("zip") { args, _ ->
            if (args.isEmpty()) return@PyCallable PyList()
            val seqs = args.map { asIterable(it) }
            val n = seqs.minOf { it.size }
            val res = mutableListOf<PyValue>()
            for (i in 0 until n) {
                res.add(PyTuple(seqs.map { it[i] }))
            }
            PyList(res)
        })

        globalScope.setLocal("sorted", PyCallable("sorted") { args, kw ->
            val items = asIterable(args[0]).toMutableList()
            val keyFn = kw["key"] as? PyCallable
            val reverse = kw["reverse"]?.let { isTruthy(it) } ?: false
            items.sortWith { a, b ->
                val ka = keyFn?.invoke(listOf(a)) ?: a
                val kb = keyFn?.invoke(listOf(b)) ?: b
                val cmp = if (compareSingle(ka, "<", kb)) -1 else if (compareSingle(ka, ">", kb)) 1 else 0
                if (reverse) -cmp else cmp
            }
            PyList(items)
        })

        globalScope.setLocal("reversed", PyCallable("reversed") { args, _ ->
            PyList(asIterable(args[0]).reversed().toMutableList())
        })

        globalScope.setLocal("map", PyCallable("map") { args, _ ->
            val fn = args[0] as? PyCallable ?: throw PythonRuntimeException("map() ожидает функцию")
            val seqs = args.drop(1).map { asIterable(it) }
            val n = seqs.minOf { it.size }
            val res = MutableList<PyValue>(n) { i -> fn.invoke(seqs.map { it[i] }) }
            PyList(res)
        })

        globalScope.setLocal("filter", PyCallable("filter") { args, _ ->
            val fn = args[0]
            val items = asIterable(args[1])
            val res = items.filter { item ->
                if (fn is PyNone) isTruthy(item)
                else if (fn is PyCallable) isTruthy(fn.invoke(listOf(item)))
                else false
            }
            PyList(res.toMutableList())
        })

        globalScope.setLocal("any", PyCallable("any") { args, _ ->
            PyBool(asIterable(args[0]).any { isTruthy(it) })
        })

        globalScope.setLocal("all", PyCallable("all") { args, _ ->
            PyBool(asIterable(args[0]).all { isTruthy(it) })
        })

        globalScope.setLocal("isinstance", PyCallable("isinstance") { args, _ ->
            PyBool(true)
        })

        globalScope.setLocal("print", PyCallable("print") { args, kw ->
            val sep = kw["sep"]?.let { reprString(it) } ?: " "
            val line = args.joinToString(sep) { reprString(it) }
            if (stdoutLines.size < 200) stdoutLines.add(line)
            PyNone
        })
    }

    fun buildMathModule(): PyModule {
        val m = PyModule("math")
        m.attrs["pi"] = PyFloat(PI)
        m.attrs["e"] = PyFloat(Math.E)
        m.attrs["tau"] = PyFloat(2.0 * PI)
        m.attrs["inf"] = PyFloat(Double.POSITIVE_INFINITY)
        m.attrs["nan"] = PyFloat(Double.NaN)
        m.attrs["sin"] = PyCallable("sin") { a, _ -> PyFloat(sin(asDouble(a[0]))) }
        m.attrs["cos"] = PyCallable("cos") { a, _ -> PyFloat(cos(asDouble(a[0]))) }
        m.attrs["tan"] = PyCallable("tan") { a, _ -> PyFloat(tan(asDouble(a[0]))) }
        m.attrs["asin"] = PyCallable("asin") { a, _ -> PyFloat(asin(asDouble(a[0]))) }
        m.attrs["acos"] = PyCallable("acos") { a, _ -> PyFloat(acos(asDouble(a[0]))) }
        m.attrs["atan"] = PyCallable("atan") { a, _ -> PyFloat(atan(asDouble(a[0]))) }
        m.attrs["atan2"] = PyCallable("atan2") { a, _ -> PyFloat(atan2(asDouble(a[0]), asDouble(a[1]))) }
        m.attrs["sinh"] = PyCallable("sinh") { a, _ -> PyFloat(sinh(asDouble(a[0]))) }
        m.attrs["cosh"] = PyCallable("cosh") { a, _ -> PyFloat(cosh(asDouble(a[0]))) }
        m.attrs["tanh"] = PyCallable("tanh") { a, _ -> PyFloat(tanh(asDouble(a[0]))) }
        m.attrs["sqrt"] = PyCallable("sqrt") { a, _ -> PyFloat(sqrt(asDouble(a[0]))) }
        m.attrs["fabs"] = PyCallable("fabs") { a, _ -> PyFloat(abs(asDouble(a[0]))) }
        m.attrs["exp"] = PyCallable("exp") { a, _ -> PyFloat(exp(asDouble(a[0]))) }
        m.attrs["pow"] = PyCallable("pow") { a, _ -> PyFloat(asDouble(a[0]).pow(asDouble(a[1]))) }
        m.attrs["log"] = PyCallable("log") { a, _ ->
            val x = asDouble(a[0])
            if (a.size > 1) PyFloat(log(x, asDouble(a[1]))) else PyFloat(ln(x))
        }
        m.attrs["log10"] = PyCallable("log10") { a, _ -> PyFloat(log10(asDouble(a[0]))) }
        m.attrs["log2"] = PyCallable("log2") { a, _ -> PyFloat(log2(asDouble(a[0]))) }
        m.attrs["floor"] = PyCallable("floor") { a, _ -> PyInt(floor(asDouble(a[0])).toLong()) }
        m.attrs["ceil"] = PyCallable("ceil") { a, _ -> PyInt(ceil(asDouble(a[0])).toLong()) }
        m.attrs["trunc"] = PyCallable("trunc") { a, _ -> PyInt(asDouble(a[0]).toLong()) }
        m.attrs["degrees"] = PyCallable("degrees") { a, _ -> PyFloat(Math.toDegrees(asDouble(a[0]))) }
        m.attrs["radians"] = PyCallable("radians") { a, _ -> PyFloat(Math.toRadians(asDouble(a[0]))) }
        m.attrs["hypot"] = PyCallable("hypot") { a, _ -> PyFloat(hypot(asDouble(a[0]), asDouble(a[1]))) }
        m.attrs["factorial"] = PyCallable("factorial") { a, _ ->
            val n = asInt(a[0]).coerceIn(0, 20)
            var r = 1L
            for (k in 2..n) r *= k
            PyInt(r)
        }
        m.attrs["gcd"] = PyCallable("gcd") { a, _ ->
            var x = abs(asLong(a[0]))
            var y = abs(asLong(a[1]))
            while (y != 0L) {
                val t = x % y
                x = y
                y = t
            }
            PyInt(x)
        }
        m.attrs["isfinite"] = PyCallable("isfinite") { a, _ -> PyBool(asDouble(a[0]).isFinite()) }
        m.attrs["isnan"] = PyCallable("isnan") { a, _ -> PyBool(asDouble(a[0]).isNaN()) }
        m.attrs["isinf"] = PyCallable("isinf") { a, _ -> PyBool(asDouble(a[0]).isInfinite()) }
        return m
    }

    private fun vectorizeMath(arg: PyValue, fn: (Double) -> Double): PyValue {
        return when (arg) {
            is PyArray -> PyArray(DoubleArray(arg.data.size) { fn(arg.data[it]) })
            is PyList -> PyArray(DoubleArray(arg.items.size) { fn(asDouble(arg.items[it])) })
            is PyTuple -> PyArray(DoubleArray(arg.items.size) { fn(asDouble(arg.items[it])) })
            else -> PyFloat(fn(asDouble(arg)))
        }
    }

    private fun vectorizeMath2(a: PyValue, b: PyValue, fn: (Double, Double) -> Double): PyValue {
        if (a is PyArray || a is PyList || b is PyArray || b is PyList) {
            val aa = asDoubleArray(a)
            val bb = asDoubleArray(b)
            val n = max(aa.size, bb.size)
            val out = DoubleArray(n) { i ->
                val x = if (aa.size == 1) aa[0] else aa[i % aa.size]
                val y = if (bb.size == 1) bb[0] else bb[i % bb.size]
                fn(x, y)
            }
            return PyArray(out)
        }
        return PyFloat(fn(asDouble(a), asDouble(b)))
    }

    fun buildNumpyModule(): PyModule {
        val np = PyModule("numpy")
        val rng = Random(42L)
        np.attrs["pi"] = PyFloat(PI)
        np.attrs["e"] = PyFloat(Math.E)
        np.attrs["inf"] = PyFloat(Double.POSITIVE_INFINITY)
        np.attrs["nan"] = PyFloat(Double.NaN)

        np.attrs["linspace"] = PyCallable("linspace") { args, kw ->
            val start = asDouble(args[0])
            val stop = asDouble(args[1])
            val num = (args.getOrNull(2) ?: kw["num"])?.let { asInt(it) }?.coerceIn(1, 20_000) ?: 50
            val endpoint = kw["endpoint"]?.let { isTruthy(it) } ?: true
            if (num == 1) {
                PyArray(doubleArrayOf(start))
            } else {
                val denom = if (endpoint) (num - 1).toDouble() else num.toDouble()
                PyArray(DoubleArray(num) { i -> start + (stop - start) * (i / denom) })
            }
        }

        np.attrs["arange"] = PyCallable("arange") { args, _ ->
            val (start, stop, step) = when (args.size) {
                1 -> Triple(0.0, asDouble(args[0]), 1.0)
                2 -> Triple(asDouble(args[0]), asDouble(args[1]), 1.0)
                else -> Triple(asDouble(args[0]), asDouble(args[1]), asDouble(args[2]))
            }
            if (step == 0.0) throw PythonRuntimeException("Шаг np.arange не может быть 0")
            val out = mutableListOf<Double>()
            var cur = start
            var guard = 0
            while (((step > 0 && cur < stop - 1e-12) || (step < 0 && cur > stop + 1e-12)) && guard < 20_000) {
                out.add(cur)
                cur += step
                guard++
            }
            PyArray(out.toDoubleArray())
        }

        np.attrs["zeros"] = PyCallable("zeros") { args, _ ->
            val shapeArg = args[0]
            if (shapeArg is PyTuple || shapeArg is PyList) {
                val dims = asIterable(shapeArg).map { asInt(it) }
                if (dims.size >= 2) {
                    val r = dims[0].coerceIn(0, 500)
                    val c = dims[1].coerceIn(0, 500)
                    return@PyCallable PyArray2D(r, c, Array(r) { DoubleArray(c) })
                }
                val n = dims.firstOrNull()?.coerceIn(0, 20_000) ?: 0
                return@PyCallable PyArray(DoubleArray(n) { 0.0 })
            }
            val n = asInt(shapeArg).coerceIn(0, 20_000)
            PyArray(DoubleArray(n) { 0.0 })
        }
        np.attrs["ones"] = PyCallable("ones") { args, _ ->
            val shapeArg = args[0]
            if (shapeArg is PyTuple || shapeArg is PyList) {
                val dims = asIterable(shapeArg).map { asInt(it) }
                if (dims.size >= 2) {
                    val r = dims[0].coerceIn(0, 500)
                    val c = dims[1].coerceIn(0, 500)
                    return@PyCallable PyArray2D(r, c, Array(r) { DoubleArray(c) { 1.0 } })
                }
                val n = dims.firstOrNull()?.coerceIn(0, 20_000) ?: 0
                return@PyCallable PyArray(DoubleArray(n) { 1.0 })
            }
            val n = asInt(shapeArg).coerceIn(0, 20_000)
            PyArray(DoubleArray(n) { 1.0 })
        }
        np.attrs["full"] = PyCallable("full") { args, _ ->
            val fillVal = asDouble(args[1])
            val shapeArg = args[0]
            if (shapeArg is PyTuple || shapeArg is PyList) {
                val dims = asIterable(shapeArg).map { asInt(it) }
                if (dims.size >= 2) {
                    val r = dims[0].coerceIn(0, 500)
                    val c = dims[1].coerceIn(0, 500)
                    return@PyCallable PyArray2D(r, c, Array(r) { DoubleArray(c) { fillVal } })
                }
            }
            val n = asInt(shapeArg).coerceIn(0, 20_000)
            PyArray(DoubleArray(n) { fillVal })
        }
        np.attrs["eye"] = PyCallable("eye") { args, _ ->
            val n = asInt(args[0]).coerceIn(1, 200)
            val m = args.getOrNull(1)?.let { asInt(it).coerceIn(1, 200) } ?: n
            PyArray2D(n, m, Array(n) { r -> DoubleArray(m) { c -> if (r == c) 1.0 else 0.0 } })
        }
        np.attrs["array"] = PyCallable("array") { args, _ ->
            tryBuildArray2D(args[0]) ?: PyArray(asDoubleArray(args[0]))
        }
        np.attrs["asarray"] = PyCallable("asarray") { args, _ ->
            tryBuildArray2D(args[0]) ?: PyArray(asDoubleArray(args[0]))
        }

        np.attrs["sin"] = PyCallable("sin") { a, _ -> vectorizeMath(a[0], ::sin) }
        np.attrs["cos"] = PyCallable("cos") { a, _ -> vectorizeMath(a[0], ::cos) }
        np.attrs["tan"] = PyCallable("tan") { a, _ -> vectorizeMath(a[0], ::tan) }
        np.attrs["arcsin"] = PyCallable("arcsin") { a, _ -> vectorizeMath(a[0], ::asin) }
        np.attrs["arccos"] = PyCallable("arccos") { a, _ -> vectorizeMath(a[0], ::acos) }
        np.attrs["arctan"] = PyCallable("arctan") { a, _ -> vectorizeMath(a[0], ::atan) }
        np.attrs["arctan2"] = PyCallable("arctan2") { a, _ -> vectorizeMath2(a[0], a[1], ::atan2) }
        np.attrs["sinh"] = PyCallable("sinh") { a, _ -> vectorizeMath(a[0], ::sinh) }
        np.attrs["cosh"] = PyCallable("cosh") { a, _ -> vectorizeMath(a[0], ::cosh) }
        np.attrs["tanh"] = PyCallable("tanh") { a, _ -> vectorizeMath(a[0], ::tanh) }
        np.attrs["sqrt"] = PyCallable("sqrt") { a, _ -> vectorizeMath(a[0], ::sqrt) }
        np.attrs["abs"] = PyCallable("abs") { a, _ -> vectorizeMath(a[0], ::abs) }
        np.attrs["fabs"] = PyCallable("fabs") { a, _ -> vectorizeMath(a[0], ::abs) }
        np.attrs["exp"] = PyCallable("exp") { a, _ -> vectorizeMath(a[0], ::exp) }
        np.attrs["log"] = PyCallable("log") { a, _ -> vectorizeMath(a[0], ::ln) }
        np.attrs["log10"] = PyCallable("log10") { a, _ -> vectorizeMath(a[0], ::log10) }
        np.attrs["log2"] = PyCallable("log2") { a, _ -> vectorizeMath(a[0], ::log2) }
        np.attrs["power"] = PyCallable("power") { a, _ -> vectorizeMath2(a[0], a[1]) { x, y -> x.pow(y) } }
        np.attrs["square"] = PyCallable("square") { a, _ -> vectorizeMath(a[0]) { it * it } }
        np.attrs["radians"] = PyCallable("radians") { a, _ -> vectorizeMath(a[0], Math::toRadians) }
        np.attrs["deg2rad"] = np.attrs["radians"]!!
        np.attrs["degrees"] = PyCallable("degrees") { a, _ -> vectorizeMath(a[0], Math::toDegrees) }
        np.attrs["rad2deg"] = np.attrs["degrees"]!!
        np.attrs["floor"] = PyCallable("floor") { a, _ -> vectorizeMath(a[0], ::floor) }
        np.attrs["ceil"] = PyCallable("ceil") { a, _ -> vectorizeMath(a[0], ::ceil) }
        np.attrs["round"] = PyCallable("round") { a, _ ->
            val d = a.getOrNull(1)?.let { asInt(it) } ?: 0
            val f = 10.0.pow(d.toDouble())
            vectorizeMath(a[0]) { round(it * f) / f }
        }
        np.attrs["sign"] = PyCallable("sign") { a, _ -> vectorizeMath(a[0], ::sign) }

        np.attrs["mean"] = PyCallable("mean") { a, _ ->
            val arr = asDoubleArray(a[0])
            PyFloat(if (arr.isEmpty()) 0.0 else arr.average())
        }
        np.attrs["average"] = np.attrs["mean"]!!
        np.attrs["median"] = PyCallable("median") { a, _ ->
            val sorted = asDoubleArray(a[0]).sortedArray()
            val n = sorted.size
            val med = when {
                n == 0 -> 0.0
                n % 2 == 1 -> sorted[n / 2]
                else -> (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0
            }
            PyFloat(med)
        }
        np.attrs["std"] = PyCallable("std") { a, _ ->
            val arr = asDoubleArray(a[0])
            if (arr.isEmpty()) PyFloat(0.0)
            else {
                val m = arr.average()
                PyFloat(sqrt(arr.sumOf { (it - m) * (it - m) } / arr.size))
            }
        }
        np.attrs["var"] = PyCallable("var") { a, _ ->
            val arr = asDoubleArray(a[0])
            if (arr.isEmpty()) PyFloat(0.0)
            else {
                val m = arr.average()
                PyFloat(arr.sumOf { (it - m) * (it - m) } / arr.size)
            }
        }
        np.attrs["sum"] = PyCallable("sum") { a, _ -> PyFloat(asDoubleArray(a[0]).sum()) }
        np.attrs["prod"] = PyCallable("prod") { a, _ ->
            var p = 1.0
            for (v in asDoubleArray(a[0])) p *= v
            PyFloat(p)
        }
        np.attrs["min"] = PyCallable("min") { a, _ -> PyFloat(asDoubleArray(a[0]).minOrNull() ?: 0.0) }
        np.attrs["max"] = PyCallable("max") { a, _ -> PyFloat(asDoubleArray(a[0]).maxOrNull() ?: 0.0) }
        np.attrs["argmin"] = PyCallable("argmin") { a, _ ->
            val arr = asDoubleArray(a[0])
            val idx = arr.indices.minByOrNull { arr[it] } ?: 0
            PyInt(idx.toLong())
        }
        np.attrs["argmax"] = PyCallable("argmax") { a, _ ->
            val arr = asDoubleArray(a[0])
            val idx = arr.indices.maxByOrNull { arr[it] } ?: 0
            PyInt(idx.toLong())
        }
        np.attrs["clip"] = PyCallable("clip") { a, _ ->
            val lo = if (a[1] is PyNone) Double.NEGATIVE_INFINITY else asDouble(a[1])
            val hi = if (a[2] is PyNone) Double.POSITIVE_INFINITY else asDouble(a[2])
            vectorizeMath(a[0]) { it.coerceIn(lo, hi) }
        }
        np.attrs["where"] = PyCallable("where") { a, _ ->
            val cond = asDoubleArray(a[0])
            val xArr = asDoubleArray(a[1])
            val yArr = asDoubleArray(a[2])
            val out = DoubleArray(cond.size) { i ->
                val xv = if (xArr.size == 1) xArr[0] else xArr[i % xArr.size]
                val yv = if (yArr.size == 1) yArr[0] else yArr[i % yArr.size]
                if (cond[i] != 0.0) xv else yv
            }
            PyArray(out)
        }
        np.attrs["dot"] = PyCallable("dot") { a, _ ->
            val aa = asDoubleArray(a[0])
            val bb = asDoubleArray(a[1])
            val n = min(aa.size, bb.size)
            var s = 0.0
            for (i in 0 until n) s += aa[i] * bb[i]
            PyFloat(s)
        }
        np.attrs["polyfit"] = PyCallable("polyfit") { a, _ ->
            val x = asDoubleArray(a[0])
            val y = asDoubleArray(a[1])
            val deg = a.getOrNull(2)?.let { asInt(it) } ?: 1
            PyArray(fitPolynomial(x, y, deg.coerceIn(0, 5)))
        }
        np.attrs["polyval"] = PyCallable("polyval") { a, _ ->
            val coeffs = asDoubleArray(a[0])
            vectorizeMath(a[1]) { xv ->
                var acc = 0.0
                for (c in coeffs) acc = acc * xv + c
                acc
            }
        }

        val linalgMod = PyModule("numpy.linalg")
        linalgMod.attrs["norm"] = PyCallable("norm") { a, _ ->
            val arr = asDoubleArray(a[0])
            PyFloat(sqrt(arr.sumOf { it * it }))
        }
        np.attrs["linalg"] = linalgMod

        val npRandom = PyModule("numpy.random")
        var npRng = Random(42L)
        npRandom.attrs["seed"] = PyCallable("seed") { a, _ ->
            npRng = Random(a.firstOrNull()?.let { asLong(it) } ?: 42L)
            PyNone
        }
        npRandom.attrs["rand"] = PyCallable("rand") { a, _ ->
            if (a.isEmpty()) PyFloat(npRng.nextDouble())
            else {
                val n = asInt(a[0]).coerceIn(1, 10_000)
                PyArray(DoubleArray(n) { npRng.nextDouble() })
            }
        }
        npRandom.attrs["normal"] = PyCallable("normal") { a, kw ->
            val loc = (kw["loc"] ?: a.getOrNull(0))?.let { asDouble(it) } ?: 0.0
            val scale = (kw["scale"] ?: a.getOrNull(1))?.let { asDouble(it) } ?: 1.0
            val sizeArg = kw["size"] ?: a.getOrNull(2)
            fun nextGauss(): Double {
                val u1 = max(1e-9, npRng.nextDouble())
                val u2 = npRng.nextDouble()
                return loc + scale * sqrt(-2.0 * ln(u1)) * cos(2.0 * PI * u2)
            }
            if (sizeArg == null) PyFloat(nextGauss())
            else PyArray(DoubleArray(asInt(sizeArg).coerceIn(1, 10_000)) { nextGauss() })
        }
        npRandom.attrs["randint"] = PyCallable("randint") { a, kw ->
            val lo = asInt(a[0])
            val hi = asInt(a[1])
            val sizeArg = kw["size"] ?: a.getOrNull(2)
            if (sizeArg == null) PyInt(npRng.nextInt(lo, max(lo + 1, hi)).toLong())
            else PyArray(DoubleArray(asInt(sizeArg).coerceIn(1, 10_000)) { npRng.nextInt(lo, max(lo + 1, hi)).toDouble() })
        }
        npRandom.attrs["uniform"] = PyCallable("uniform") { a, kw ->
            val lo = a.getOrNull(0)?.let { asDouble(it) } ?: 0.0
            val hi = a.getOrNull(1)?.let { asDouble(it) } ?: 1.0
            val sizeArg = kw["size"] ?: a.getOrNull(2)
            if (sizeArg == null) PyFloat(lo + (hi - lo) * npRng.nextDouble())
            else PyArray(DoubleArray(asInt(sizeArg).coerceIn(1, 10_000)) { lo + (hi - lo) * npRng.nextDouble() })
        }
        np.attrs["random"] = npRandom
        return np
    }

    private fun fitPolynomial(x: DoubleArray, y: DoubleArray, deg: Int): DoubleArray {
        val n = min(x.size, y.size)
        if (n == 0) return doubleArrayOf(0.0)
        val d = min(deg, max(0, n - 1))
        val m = d + 1
        val mat = Array(m) { DoubleArray(m + 1) }
        for (row in 0 until m) {
            for (col in 0 until m) {
                var s = 0.0
                for (i in 0 until n) s += x[i].pow((row + col).toDouble())
                mat[row][col] = s
            }
            var rhs = 0.0
            for (i in 0 until n) rhs += y[i] * x[i].pow(row.toDouble())
            mat[row][m] = rhs
        }
        // Gaussian elimination with partial pivoting
        for (col in 0 until m) {
            var pivot = col
            for (r in col + 1 until m) {
                if (abs(mat[r][col]) > abs(mat[pivot][col])) pivot = r
            }
            val tmp = mat[col]; mat[col] = mat[pivot]; mat[pivot] = tmp
            val div = mat[col][col]
            if (abs(div) < 1e-12) continue
            for (c in col..m) mat[col][c] /= div
            for (r in 0 until m) {
                if (r == col) continue
                val f = mat[r][col]
                for (c in col..m) mat[r][c] -= f * mat[col][c]
            }
        }
        // Return highest degree first (numpy.polyfit convention)
        return DoubleArray(m) { idx -> mat[m - 1 - idx][m] }
    }

    fun buildRandomModule(): PyModule {
        val m = PyModule("random")
        var rng = Random(42L)
        m.attrs["seed"] = PyCallable("seed") { a, _ ->
            rng = Random(a.firstOrNull()?.let { asLong(it) } ?: 42L)
            PyNone
        }
        m.attrs["random"] = PyCallable("random") { _, _ -> PyFloat(rng.nextDouble()) }
        m.attrs["uniform"] = PyCallable("uniform") { a, _ ->
            val lo = asDouble(a[0])
            val hi = asDouble(a[1])
            PyFloat(lo + (hi - lo) * rng.nextDouble())
        }
        m.attrs["randint"] = PyCallable("randint") { a, _ ->
            val lo = asInt(a[0])
            val hi = asInt(a[1])
            PyInt(rng.nextInt(lo, max(lo + 1, hi + 1)).toLong())
        }
        m.attrs["choice"] = PyCallable("choice") { a, _ ->
            val seq = asIterable(a[0])
            if (seq.isEmpty()) throw PythonRuntimeException("choice() на пустой последовательности")
            seq[rng.nextInt(seq.size)]
        }
        m.attrs["shuffle"] = PyCallable("shuffle") { a, _ ->
            val list = a[0] as? PyList ?: return@PyCallable PyNone
            list.items.shuffle(rng)
            PyNone
        }
        m.attrs["gauss"] = PyCallable("gauss") { a, _ ->
            val mu = a.getOrNull(0)?.let { asDouble(it) } ?: 0.0
            val sigma = a.getOrNull(1)?.let { asDouble(it) } ?: 1.0
            val u1 = max(1e-9, rng.nextDouble())
            val u2 = rng.nextDouble()
            PyFloat(mu + sigma * sqrt(-2.0 * ln(u1)) * cos(2.0 * PI * u2))
        }
        return m
    }

    fun buildStatisticsModule(): PyModule {
        val m = PyModule("statistics")
        m.attrs["mean"] = PyCallable("mean") { a, _ -> PyFloat(asDoubleArray(a[0]).average()) }
        m.attrs["median"] = PyCallable("median") { a, _ ->
            val s = asDoubleArray(a[0]).sortedArray()
            if (s.isEmpty()) PyFloat(0.0)
            else if (s.size % 2 == 1) PyFloat(s[s.size / 2])
            else PyFloat((s[s.size / 2 - 1] + s[s.size / 2]) / 2.0)
        }
        m.attrs["stdev"] = PyCallable("stdev") { a, _ ->
            val arr = asDoubleArray(a[0])
            if (arr.size < 2) PyFloat(0.0)
            else {
                val mean = arr.average()
                PyFloat(sqrt(arr.sumOf { (it - mean) * (it - mean) } / (arr.size - 1)))
            }
        }
        m.attrs["pstdev"] = PyCallable("pstdev") { a, _ ->
            val arr = asDoubleArray(a[0])
            if (arr.isEmpty()) PyFloat(0.0)
            else {
                val mean = arr.average()
                PyFloat(sqrt(arr.sumOf { (it - mean) * (it - mean) } / arr.size))
            }
        }
        m.attrs["variance"] = PyCallable("variance") { a, _ ->
            val arr = asDoubleArray(a[0])
            if (arr.size < 2) PyFloat(0.0)
            else {
                val mean = arr.average()
                PyFloat(arr.sumOf { (it - mean) * (it - mean) } / (arr.size - 1))
            }
        }
        return m
    }

    fun resolveBuiltinAttribute(target: PyValue, attr: String, evalExpr: ((String) -> PyValue)? = null): PyValue {
        return when (target) {
            is PyModule -> target.attrs[attr]
                ?: throw PythonRuntimeException("Модуль '${target.name}' не содержит '$attr'")
            is PyObject -> target.attrs[attr]
                ?: throw PythonRuntimeException("Объект '${target.typeName}' не содержит '$attr'")
            is PyList -> resolveListMethod(target, attr)
            is PyString -> resolveStringMethod(target, attr)
            is PyDict -> resolveDictMethod(target, attr)
            is PyArray -> resolveArrayMethod(target, attr)
            is PyArray2D -> resolveArray2DMethod(target, attr)
            is PySet -> resolveSetMethod(target, attr)
            else -> throw PythonRuntimeException("Тип ${typeName(target)} не поддерживает атрибут '$attr'")
        }
    }

    private fun resolveListMethod(list: PyList, attr: String): PyValue = when (attr) {
        "append" -> PyCallable("append") { a, _ -> list.items.add(a[0]); PyNone }
        "extend" -> PyCallable("extend") { a, _ -> list.items.addAll(asIterable(a[0])); PyNone }
        "insert" -> PyCallable("insert") { a, _ ->
            val idx = asInt(a[0]).coerceIn(0, list.items.size)
            list.items.add(idx, a[1])
            PyNone
        }
        "pop" -> PyCallable("pop") { a, _ ->
            if (list.items.isEmpty()) throw PythonRuntimeException("pop() из пустого списка")
            val rawIdx = a.firstOrNull()?.let { asInt(it) } ?: (list.items.size - 1)
            val idx = if (rawIdx < 0) list.items.size + rawIdx else rawIdx
            list.items.removeAt(idx.coerceIn(0, list.items.lastIndex))
        }
        "clear" -> PyCallable("clear") { _, _ -> list.items.clear(); PyNone }
        "copy" -> PyCallable("copy") { _, _ -> PyList(list.items.toMutableList()) }
        "reverse" -> PyCallable("reverse") { _, _ -> list.items.reverse(); PyNone }
        "sort" -> PyCallable("sort") { _, kw ->
            val reverse = kw["reverse"]?.let { isTruthy(it) } ?: false
            val keyFn = kw["key"] as? PyCallable
            list.items.sortWith { a, b ->
                val ka = keyFn?.invoke(listOf(a)) ?: a
                val kb = keyFn?.invoke(listOf(b)) ?: b
                val cmp = if (compareSingle(ka, "<", kb)) -1 else if (compareSingle(ka, ">", kb)) 1 else 0
                if (reverse) -cmp else cmp
            }
            PyNone
        }
        "count" -> PyCallable("count") { a, _ -> PyInt(list.items.count { equalsPy(it, a[0]) }.toLong()) }
        "index" -> PyCallable("index") { a, _ ->
            val idx = list.items.indexOfFirst { equalsPy(it, a[0]) }
            if (idx < 0) throw PythonRuntimeException("Элемент не найден в списке")
            PyInt(idx.toLong())
        }
        else -> throw PythonRuntimeException("list не имеет метода '$attr'")
    }

    private fun resolveSetMethod(set: PySet, attr: String): PyValue = when (attr) {
        "add" -> PyCallable("add") { a, _ -> set.items.add(a[0]); PyNone }
        "remove", "discard" -> PyCallable(attr) { a, _ -> set.items.remove(a[0]); PyNone }
        "clear" -> PyCallable("clear") { _, _ -> set.items.clear(); PyNone }
        else -> throw PythonRuntimeException("set не имеет метода '$attr'")
    }

    private fun resolveStringMethod(str: PyString, attr: String): PyValue = when (attr) {
        "strip" -> PyCallable("strip") { a, _ ->
            val chars = a.firstOrNull()?.let { reprString(it).toCharArray() }
            PyString(if (chars == null) str.value.trim() else str.value.trim(*chars))
        }
        "lstrip" -> PyCallable("lstrip") { _, _ -> PyString(str.value.trimStart()) }
        "rstrip" -> PyCallable("rstrip") { _, _ -> PyString(str.value.trimEnd()) }
        "upper" -> PyCallable("upper") { _, _ -> PyString(str.value.uppercase()) }
        "lower" -> PyCallable("lower") { _, _ -> PyString(str.value.lowercase()) }
        "replace" -> PyCallable("replace") { a, _ ->
            PyString(str.value.replace(reprString(a[0]), reprString(a[1])))
        }
        "split" -> PyCallable("split") { a, _ ->
            val parts = if (a.isEmpty() || a[0] is PyNone) {
                str.value.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            } else {
                str.value.split(reprString(a[0]))
            }
            PyList(parts.map { PyString(it) }.toMutableList())
        }
        "join" -> PyCallable("join") { a, _ ->
            PyString(asIterable(a[0]).joinToString(str.value) { reprString(it) })
        }
        "startswith" -> PyCallable("startswith") { a, _ -> PyBool(str.value.startsWith(reprString(a[0]))) }
        "endswith" -> PyCallable("endswith") { a, _ -> PyBool(str.value.endsWith(reprString(a[0]))) }
        "find" -> PyCallable("find") { a, _ -> PyInt(str.value.indexOf(reprString(a[0])).toLong()) }
        "format" -> PyCallable("format") { a, kw ->
            var argIdx = 0
            val result = Regex("\\{([^}]*)\\}").replace(str.value) { mr ->
                val inside = mr.groupValues[1]
                val colonIdx = inside.indexOf(':')
                val namePart = (if (colonIdx >= 0) inside.substring(0, colonIdx) else inside).trim()
                val specPart = if (colonIdx >= 0) inside.substring(colonIdx + 1).trim() else ""
                val v = when {
                    namePart.isEmpty() -> a.getOrNull(argIdx++) ?: PyNone
                    namePart.toIntOrNull() != null -> a.getOrNull(namePart.toInt()) ?: PyNone
                    else -> kw[namePart] ?: PyNone
                }
                formatValueWithSpec(v, specPart)
            }
            PyString(result)
        }
        else -> throw PythonRuntimeException("str не имеет метода '$attr'")
    }

    private fun resolveDictMethod(dict: PyDict, attr: String): PyValue = when (attr) {
        "get" -> PyCallable("get") { a, _ ->
            val k = a[0]
            dict.map.entries.firstOrNull { equalsPy(it.key, k) }?.value ?: a.getOrNull(1) ?: PyNone
        }
        "keys" -> PyCallable("keys") { _, _ -> PyList(dict.map.keys.toMutableList()) }
        "values" -> PyCallable("values") { _, _ -> PyList(dict.map.values.toMutableList()) }
        "items" -> PyCallable("items") { _, _ ->
            PyList(dict.map.entries.map { PyTuple(listOf(it.key, it.value)) }.toMutableList())
        }
        "pop" -> PyCallable("pop") { a, _ ->
            val k = a[0]
            val foundKey = dict.map.keys.firstOrNull { equalsPy(it, k) }
            if (foundKey != null) dict.map.remove(foundKey)!! else a.getOrNull(1) ?: PyNone
        }
        "clear" -> PyCallable("clear") { _, _ -> dict.map.clear(); PyNone }
        "copy" -> PyCallable("copy") { _, _ -> PyDict(LinkedHashMap(dict.map)) }
        "update" -> PyCallable("update") { a, _ ->
            val other = a.firstOrNull()
            if (other is PyDict) dict.map.putAll(other.map)
            PyNone
        }
        else -> throw PythonRuntimeException("dict не имеет метода '$attr'")
    }

    private fun resolveArrayMethod(arr: PyArray, attr: String): PyValue = when (attr) {
        "tolist" -> PyCallable("tolist") { _, _ -> PyList(arr.data.map { PyFloat(it) }.toMutableList()) }
        "copy" -> PyCallable("copy") { _, _ -> PyArray(arr.data.copyOf()) }
        "min" -> PyCallable("min") { _, _ -> PyFloat(arr.data.minOrNull() ?: 0.0) }
        "max" -> PyCallable("max") { _, _ -> PyFloat(arr.data.maxOrNull() ?: 0.0) }
        "sum" -> PyCallable("sum") { _, _ -> PyFloat(arr.data.sum()) }
        "mean" -> PyCallable("mean") { _, _ -> PyFloat(if (arr.data.isEmpty()) 0.0 else arr.data.average()) }
        "std" -> PyCallable("std") { _, _ ->
            if (arr.data.isEmpty()) PyFloat(0.0)
            else {
                val m = arr.data.average()
                PyFloat(sqrt(arr.data.sumOf { (it - m) * (it - m) } / arr.data.size))
            }
        }
        "size" -> PyInt(arr.data.size.toLong())
        "ndim" -> PyInt(1L)
        "shape" -> PyTuple(listOf(PyInt(arr.data.size.toLong())))
        else -> throw PythonRuntimeException("ndarray не имеет атрибута '$attr'")
    }

    private fun resolveArray2DMethod(mat: PyArray2D, attr: String): PyValue = when (attr) {
        "tolist" -> PyCallable("tolist") { _, _ ->
            PyList(mat.rowsData.map { row -> PyList(row.map { PyFloat(it) }.toMutableList()) }.toMutableList())
        }
        "copy" -> PyCallable("copy") { _, _ ->
            PyArray2D(mat.rows, mat.cols, Array(mat.rows) { r -> mat.rowsData[r].copyOf() })
        }
        "flatten", "ravel" -> PyCallable(attr) { _, _ -> PyArray(asDoubleArray(mat)) }
        "min" -> PyCallable("min") { _, _ -> PyFloat(asDoubleArray(mat).minOrNull() ?: 0.0) }
        "max" -> PyCallable("max") { _, _ -> PyFloat(asDoubleArray(mat).maxOrNull() ?: 0.0) }
        "sum" -> PyCallable("sum") { _, _ -> PyFloat(asDoubleArray(mat).sum()) }
        "mean" -> PyCallable("mean") { _, _ ->
            val flat = asDoubleArray(mat)
            PyFloat(if (flat.isEmpty()) 0.0 else flat.average())
        }
        "T" -> PyArray2D(
            mat.cols,
            mat.rows,
            Array(mat.cols) { c -> DoubleArray(mat.rows) { r -> mat.rowsData[r][c] } }
        )
        "size" -> PyInt((mat.rows * mat.cols).toLong())
        "ndim" -> PyInt(2L)
        "shape" -> PyTuple(listOf(PyInt(mat.rows.toLong()), PyInt(mat.cols.toLong())))
        else -> throw PythonRuntimeException("ndarray не имеет атрибута '$attr'")
    }
}
