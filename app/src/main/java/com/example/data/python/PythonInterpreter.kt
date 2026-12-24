package com.example.data.python

import kotlinx.coroutines.CancellationException
import kotlin.math.min

class PythonInterpreter private constructor(
    private val beforeStepCheck: (() -> Unit)?
) {
    private val adapter = PythonMatplotlibAdapter()
    private val patchesModule = adapter.buildPatchesModule()
    private val pyplotModule = adapter.buildPyplotModule()
    private val matplotlibModule = adapter.buildMatplotlibRootModule(pyplotModule, patchesModule)
    private val mathModule = PyStdlib.buildMathModule()
    private val numpyModule = PyStdlib.buildNumpyModule()
    private val randomModule = PyStdlib.buildRandomModule()
    private val statisticsModule = PyStdlib.buildStatisticsModule()

    private var steps = 0
    private var recursionDepth = 0
    private val maxSteps = 250_000
    private val maxRecursion = 80

    private fun tick() {
        beforeStepCheck?.invoke()
        steps++
        if (steps > maxSteps) {
            throw PythonRuntimeException("Превышен лимит шагов выполнения скрипта")
        }
    }

    private fun getModule(name: String): PyModule? = when (name) {
        "matplotlib" -> matplotlibModule
        "matplotlib.pyplot", "pylab" -> pyplotModule
        "matplotlib.patches" -> patchesModule
        "numpy" -> numpyModule
        "numpy.linalg" -> numpyModule.attrs["linalg"] as? PyModule
        "numpy.random" -> numpyModule.attrs["random"] as? PyModule
        "math" -> mathModule
        "random" -> randomModule
        "statistics" -> statisticsModule
        else -> null
    }

    private fun createRootScope(): PyScope {
        val root = PyScope()
        PyStdlib.installBuiltins(root, adapter.state.stdoutLines)
        // Convenience pre-bindings in case an LLM snippet uses plt/np/math without importing
        root.setLocal("plt", pyplotModule)
        root.setLocal("patches", patchesModule)
        root.setLocal("np", numpyModule)
        root.setLocal("math", mathModule)
        return root
    }

    private fun run(source: String): PlotCanvasState {
        val tokens = PythonLexer.tokenize(source)
        val stmts = PythonAstParser(tokens).parseModule()
        val globalScope = createRootScope()
        execBlock(stmts, globalScope)
        return adapter.state
    }

    private fun execBlock(stmts: List<PyStmt>, scope: PyScope) {
        for (stmt in stmts) {
            tick()
            execStmt(stmt, scope)
        }
    }

    private fun execStmt(stmt: PyStmt, scope: PyScope) {
        when (stmt) {
            is PyStmt.Pass -> Unit
            is PyStmt.Break -> throw PyBreakSignal()
            is PyStmt.Continue -> throw PyContinueSignal()
            is PyStmt.Return -> {
                val v = stmt.value?.let { evalExpr(it, scope) } ?: PyNone
                throw PyReturnSignal(v)
            }
            is PyStmt.ExprStmt -> {
                evalExpr(stmt.expr, scope)
            }
            is PyStmt.Assign -> {
                val rhs = evalExpr(stmt.value, scope)
                for (t in stmt.targets) {
                    assignTarget(t, rhs, scope)
                }
            }
            is PyStmt.AugAssign -> {
                val current = evalExpr(stmt.target, scope)
                val rhs = evalExpr(stmt.value, scope)
                val updated = PyStdlib.applyBinary(current, stmt.op, rhs)
                assignTarget(stmt.target, updated, scope)
            }
            is PyStmt.If -> {
                var executed = false
                for ((condExpr, body) in stmt.branches) {
                    if (PyStdlib.isTruthy(evalExpr(condExpr, scope))) {
                        execBlock(body, scope)
                        executed = true
                        break
                    }
                }
                if (!executed && stmt.elseBody.isNotEmpty()) {
                    execBlock(stmt.elseBody, scope)
                }
            }
            is PyStmt.For -> {
                val items = PyStdlib.asIterable(evalExpr(stmt.iterable, scope))
                for (item in items) {
                    tick()
                    assignTarget(stmt.target, item, scope)
                    try {
                        execBlock(stmt.body, scope)
                    } catch (_: PyBreakSignal) {
                        break
                    } catch (_: PyContinueSignal) {
                        continue
                    }
                }
            }
            is PyStmt.While -> {
                while (PyStdlib.isTruthy(evalExpr(stmt.cond, scope))) {
                    tick()
                    try {
                        execBlock(stmt.body, scope)
                    } catch (_: PyBreakSignal) {
                        break
                    } catch (_: PyContinueSignal) {
                        continue
                    }
                }
            }
            is PyStmt.Def -> {
                val fn = makeUserFunction(stmt.name, stmt.params, stmt.body, scope)
                scope.setLocal(stmt.name, fn)
            }
            is PyStmt.TryExcept -> {
                try {
                    execBlock(stmt.tryBody, scope)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (ret: PyReturnSignal) {
                    throw ret
                } catch (brk: PyBreakSignal) {
                    throw brk
                } catch (cont: PyContinueSignal) {
                    throw cont
                } catch (_: Throwable) {
                    if (stmt.exceptBody.isNotEmpty()) {
                        execBlock(stmt.exceptBody, scope)
                    }
                }
            }
            is PyStmt.Import -> {
                for ((modName, alias) in stmt.items) {
                    val mod = getModule(modName)
                    if (alias != null) {
                        scope.setLocal(alias, mod ?: PyModule(modName))
                    } else {
                        val topName = modName.substringBefore('.')
                        val topMod = getModule(topName) ?: mod ?: PyModule(topName)
                        scope.setLocal(topName, topMod)
                    }
                }
            }
            is PyStmt.FromImport -> {
                val mod = getModule(stmt.moduleName)
                if (mod != null) {
                    for ((itemName, alias) in stmt.names) {
                        if (itemName == "*") {
                            for ((k, v) in mod.attrs) {
                                scope.setLocal(k, v)
                            }
                        } else {
                            val bound = mod.attrs[itemName]
                                ?: getModule("${stmt.moduleName}.$itemName")
                                ?: continue
                            scope.setLocal(alias ?: itemName, bound)
                        }
                    }
                }
            }
        }
    }

    private fun makeUserFunction(
        fnName: String,
        params: List<PyParam>,
        body: List<PyStmt>,
        definingScope: PyScope
    ): PyCallable {
        val defaultValues = params.map { p -> p.defaultExpr?.let { evalExpr(it, definingScope) } }
        return PyCallable(fnName) { posArgs, kwArgs ->
            if (recursionDepth >= maxRecursion) {
                throw PythonRuntimeException("Превышена глубина рекурсии в '$fnName'")
            }
            recursionDepth++
            try {
                val fnScope = PyScope(definingScope)
                var posIdx = 0
                val extraPos = mutableListOf<PyValue>()
                val usedKw = LinkedHashSet<String>()

                for ((i, p) in params.withIndex()) {
                    when {
                        p.isVarArg -> {
                            while (posIdx < posArgs.size) {
                                extraPos.add(posArgs[posIdx++])
                            }
                            fnScope.setLocal(p.name, PyTuple(extraPos))
                        }
                        p.isKwArg -> {
                            val kwDict = PyDict()
                            for ((k, v) in kwArgs) {
                                if (k !in usedKw) kwDict.map[PyString(k)] = v
                            }
                            fnScope.setLocal(p.name, kwDict)
                        }
                        else -> {
                            val valBound = when {
                                posIdx < posArgs.size -> posArgs[posIdx++]
                                kwArgs.containsKey(p.name) -> {
                                    usedKw.add(p.name)
                                    kwArgs[p.name]!!
                                }
                                defaultValues[i] != null -> defaultValues[i]!!
                                else -> throw PythonRuntimeException("Функции '$fnName' не передан аргумент '${p.name}'")
                            }
                            fnScope.setLocal(p.name, valBound)
                        }
                    }
                }
                try {
                    execBlock(body, fnScope)
                } catch (ret: PyReturnSignal) {
                    return@PyCallable ret.value
                }
                PyNone
            } finally {
                recursionDepth--
            }
        }
    }

    private fun assignTarget(target: PyExpr, value: PyValue, scope: PyScope) {
        when (target) {
            is PyExpr.Name -> scope.setAssign(target.id, value)
            is PyExpr.TupleExpr -> {
                val seq = PyStdlib.asIterable(value)
                target.items.forEachIndexed { idx, subTarget ->
                    val elem = seq.getOrNull(idx)
                        ?: throw PythonRuntimeException("Недостаточно значений для распаковки")
                    assignTarget(subTarget, elem, scope)
                }
            }
            is PyExpr.ListExpr -> {
                val seq = PyStdlib.asIterable(value)
                target.items.forEachIndexed { idx, subTarget ->
                    val elem = seq.getOrNull(idx)
                        ?: throw PythonRuntimeException("Недостаточно значений для распаковки")
                    assignTarget(subTarget, elem, scope)
                }
            }
            is PyExpr.Subscript -> {
                val container = evalExpr(target.target, scope)
                if (container is PyArray2D && target.index is PyExpr.TupleExpr && target.index.items.size == 2) {
                    val rIdx = normalizeIndex(PyStdlib.asInt(evalExpr(target.index.items[0], scope)), container.rows)
                    val cIdx = normalizeIndex(PyStdlib.asInt(evalExpr(target.index.items[1], scope)), container.cols)
                    container.rowsData[rIdx][cIdx] = PyStdlib.asDouble(value)
                    return
                }
                val key = evalExpr(target.index, scope)
                when (container) {
                    is PyList -> {
                        var idx = PyStdlib.asInt(key)
                        if (idx < 0) idx += container.items.size
                        container.items[idx] = value
                    }
                    is PyDict -> {
                        val existingKey = container.map.keys.firstOrNull { PyStdlib.equalsPy(it, key) }
                        if (existingKey != null) container.map[existingKey] = value
                        else container.map[key] = value
                    }
                    is PyArray -> {
                        var idx = PyStdlib.asInt(key)
                        if (idx < 0) idx += container.data.size
                        container.data[idx] = PyStdlib.asDouble(value)
                    }
                    is PyArray2D -> {
                        val rIdx = normalizeIndex(PyStdlib.asInt(key), container.rows)
                        val rowArr = PyStdlib.asDoubleArray(value)
                        for (c in 0 until min(container.cols, rowArr.size)) {
                            container.rowsData[rIdx][c] = rowArr[c]
                        }
                    }
                    else -> throw PythonRuntimeException("Присваивание по индексу не поддерживается для ${PyStdlib.typeName(container)}")
                }
            }
            is PyExpr.Attribute -> {
                val obj = evalExpr(target.obj, scope)
                if (obj is PyObject) obj.attrs[target.attr] = value
            }
            else -> throw PythonRuntimeException("Недопустимая цель присваивания")
        }
    }

    private fun evalExpr(expr: PyExpr, scope: PyScope): PyValue {
        tick()
        return when (expr) {
            PyExpr.NoneLit -> PyNone
            is PyExpr.BoolLit -> PyBool(expr.value)
            is PyExpr.IntLit -> PyInt(expr.value)
            is PyExpr.FloatLit -> PyFloat(expr.value)
            is PyExpr.StrLit -> PyString(expr.value)
            is PyExpr.FStrLit -> {
                val rendered = PyStdlib.formatFString(expr.template) { subCode ->
                    val tokens = PythonLexer.tokenize(subCode)
                    val parsedExpr = PythonAstParser(tokens).parseExpr()
                    evalExpr(parsedExpr, scope)
                }
                PyString(rendered)
            }
            is PyExpr.Name -> {
                scope.getOrNull(expr.id)
                    ?: throw PythonRuntimeException("Неизвестное имя '${expr.id}'")
            }
            is PyExpr.ListExpr -> PyList(expr.items.mapTo(mutableListOf()) { evalExpr(it, scope) })
            is PyExpr.TupleExpr -> PyTuple(expr.items.map { evalExpr(it, scope) })
            is PyExpr.SetExpr -> PySet(expr.items.mapTo(LinkedHashSet()) { evalExpr(it, scope) })
            is PyExpr.DictExpr -> {
                val map = LinkedHashMap<PyValue, PyValue>()
                for ((kExpr, vExpr) in expr.entries) {
                    map[evalExpr(kExpr, scope)] = evalExpr(vExpr, scope)
                }
                PyDict(map)
            }
            is PyExpr.ListComp -> {
                val result = mutableListOf<PyValue>()
                evalCompClauses(expr.clauses, 0, expr.element, scope, result)
                PyList(result)
            }
            is PyExpr.UnaryOp -> PyStdlib.applyUnary(expr.op, evalExpr(expr.operand, scope))
            is PyExpr.BinOp -> {
                when (expr.op) {
                    "and" -> {
                        val l = evalExpr(expr.left, scope)
                        if (!PyStdlib.isTruthy(l)) l else evalExpr(expr.right, scope)
                    }
                    "or" -> {
                        val l = evalExpr(expr.left, scope)
                        if (PyStdlib.isTruthy(l)) l else evalExpr(expr.right, scope)
                    }
                    else -> PyStdlib.applyBinary(
                        evalExpr(expr.left, scope),
                        expr.op,
                        evalExpr(expr.right, scope)
                    )
                }
            }
            is PyExpr.Compare -> {
                // Handle elementwise array comparison like np.where(x > 0, x, 0)
                var curLeft = evalExpr(expr.first, scope)
                if (expr.pairs.size == 1 && (curLeft is PyArray)) {
                    val (op, rhsExpr) = expr.pairs[0]
                    if (op in listOf("==", "!=", "<", "<=", ">", ">=")) {
                        val rhs = evalExpr(rhsExpr, scope)
                        return PyStdlib.applyBinary(curLeft, op, rhs)
                    }
                }
                var allOk = true
                for ((op, rhsExpr) in expr.pairs) {
                    val rhs = evalExpr(rhsExpr, scope)
                    if (!PyStdlib.compareSingle(curLeft, op, rhs)) {
                        allOk = false
                        break
                    }
                    curLeft = rhs
                }
                PyBool(allOk)
            }
            is PyExpr.IfExp -> {
                if (PyStdlib.isTruthy(evalExpr(expr.test, scope))) evalExpr(expr.body, scope)
                else evalExpr(expr.elseBody, scope)
            }
            is PyExpr.Subscript -> evalSubscript(expr.target, expr.index, scope)
            is PyExpr.Slice -> PyNone
            is PyExpr.Attribute -> {
                val obj = evalExpr(expr.obj, scope)
                PyStdlib.resolveBuiltinAttribute(obj, expr.attr)
            }
            is PyExpr.Lambda -> {
                val params = expr.params
                val bodyExpr = expr.body
                val defVals = params.map { p -> p.defaultExpr?.let { evalExpr(it, scope) } }
                PyCallable("<lambda>") { posArgs, kwArgs ->
                    val fnScope = PyScope(scope)
                    params.forEachIndexed { idx, p ->
                        val v = posArgs.getOrNull(idx) ?: kwArgs[p.name] ?: defVals[idx]
                            ?: throw PythonRuntimeException("lambda не получила аргумент '${p.name}'")
                        fnScope.setLocal(p.name, v)
                    }
                    evalExpr(bodyExpr, fnScope)
                }
            }
            is PyExpr.Call -> {
                val calleeVal = evalExpr(expr.callee, scope)
                val callable = calleeVal as? PyCallable
                    ?: throw PythonRuntimeException("Объект ${PyStdlib.typeName(calleeVal)} нельзя вызвать как функцию")
                val posArgs = mutableListOf<PyValue>()
                val kwArgs = LinkedHashMap<String, PyValue>()
                for (arg in expr.args) {
                    when {
                        arg.isStar -> posArgs.addAll(PyStdlib.asIterable(evalExpr(arg.expr, scope)))
                        arg.isDoubleStar -> {
                            val d = evalExpr(arg.expr, scope)
                            if (d is PyDict) {
                                for ((k, v) in d.map) kwArgs[PyStdlib.reprString(k)] = v
                            }
                        }
                        arg.name != null -> kwArgs[arg.name] = evalExpr(arg.expr, scope)
                        else -> posArgs.add(evalExpr(arg.expr, scope))
                    }
                }
                callable.invoke(posArgs, kwArgs)
            }
        }
    }

    private fun evalCompClauses(
        clauses: List<PyCompClause>,
        clauseIdx: Int,
        elementExpr: PyExpr,
        parentScope: PyScope,
        out: MutableList<PyValue>
    ) {
        if (clauseIdx >= clauses.size) {
            out.add(evalExpr(elementExpr, parentScope))
            return
        }
        val clause = clauses[clauseIdx]
        val compScope = PyScope(parentScope)
        val items = PyStdlib.asIterable(evalExpr(clause.iterable, parentScope))
        for (item in items) {
            tick()
            assignTarget(clause.target, item, compScope)
            val passAll = clause.conditions.all { cond -> PyStdlib.isTruthy(evalExpr(cond, compScope)) }
            if (passAll) {
                evalCompClauses(clauses, clauseIdx + 1, elementExpr, compScope, out)
            }
        }
    }

    private fun computeSliceIndices(size: Int, sliceExpr: PyExpr.Slice, scope: PyScope): List<Int> {
        val step = sliceExpr.step?.let { PyStdlib.asInt(evalExpr(it, scope)) } ?: 1
        if (step == 0) throw PythonRuntimeException("Шаг среза не может быть 0")
        val (start, stop) = resolveSliceBounds(
            size = size,
            rawStart = sliceExpr.start?.let { PyStdlib.asInt(evalExpr(it, scope)) },
            rawStop = sliceExpr.stop?.let { PyStdlib.asInt(evalExpr(it, scope)) },
            step = step
        )
        return collectSliceIndices(start, stop, step)
    }

    private fun evalSubscript(targetExpr: PyExpr, indexExpr: PyExpr, scope: PyScope): PyValue {
        val target = evalExpr(targetExpr, scope)
        if (target is PyObject && target.onSubscriptGet != null) {
            return target.onSubscriptGet.invoke(evalExpr(indexExpr, scope))
        }

        // Handle 2D matrix indexing / slicing such as poly[:, 0], poly[1:3, :], poly[0, 1]
        if (target is PyArray2D) {
            if (indexExpr is PyExpr.TupleExpr && indexExpr.items.size >= 2) {
                val rowExpr = indexExpr.items[0]
                val colExpr = indexExpr.items[1]
                return when {
                    rowExpr is PyExpr.Slice && colExpr is PyExpr.Slice -> {
                        val rIdx = computeSliceIndices(target.rows, rowExpr, scope)
                        val cIdx = computeSliceIndices(target.cols, colExpr, scope)
                        val out = Array(rIdx.size) { ri ->
                            DoubleArray(cIdx.size) { ci -> target.rowsData[rIdx[ri]][cIdx[ci]] }
                        }
                        PyArray2D(rIdx.size, cIdx.size, out)
                    }
                    rowExpr is PyExpr.Slice -> {
                        val rIdx = computeSliceIndices(target.rows, rowExpr, scope)
                        val c = normalizeIndex(PyStdlib.asInt(evalExpr(colExpr, scope)), target.cols)
                        PyArray(DoubleArray(rIdx.size) { ri -> target.rowsData[rIdx[ri]][c] })
                    }
                    colExpr is PyExpr.Slice -> {
                        val r = normalizeIndex(PyStdlib.asInt(evalExpr(rowExpr, scope)), target.rows)
                        val cIdx = computeSliceIndices(target.cols, colExpr, scope)
                        PyArray(DoubleArray(cIdx.size) { ci -> target.rowsData[r][cIdx[ci]] })
                    }
                    else -> {
                        val r = normalizeIndex(PyStdlib.asInt(evalExpr(rowExpr, scope)), target.rows)
                        val c = normalizeIndex(PyStdlib.asInt(evalExpr(colExpr, scope)), target.cols)
                        PyFloat(target.rowsData[r][c])
                    }
                }
            }
            if (indexExpr is PyExpr.Slice) {
                val rIdx = computeSliceIndices(target.rows, indexExpr, scope)
                val out = Array(rIdx.size) { ri -> target.rowsData[rIdx[ri]].copyOf() }
                return PyArray2D(rIdx.size, target.cols, out)
            }
            val r = normalizeIndex(PyStdlib.asInt(evalExpr(indexExpr, scope)), target.rows)
            return PyArray(target.rowsData[r].copyOf())
        }

        if (indexExpr is PyExpr.Slice) {
            val size = when (target) {
                is PyList -> target.items.size
                is PyTuple -> target.items.size
                is PyString -> target.value.length
                is PyArray -> target.data.size
                else -> throw PythonRuntimeException("Срез не поддерживается для ${PyStdlib.typeName(target)}")
            }
            val indices = computeSliceIndices(size, indexExpr, scope)
            return when (target) {
                is PyList -> PyList(indices.mapTo(mutableListOf()) { target.items[it] })
                is PyTuple -> PyTuple(indices.map { target.items[it] })
                is PyString -> PyString(indices.map { target.value[it] }.joinToString(""))
                is PyArray -> PyArray(DoubleArray(indices.size) { target.data[indices[it]] })
                else -> PyNone
            }
        }

        val idxVal = evalExpr(indexExpr, scope)
        return when (target) {
            is PyDict -> {
                target.map.entries.firstOrNull { PyStdlib.equalsPy(it.key, idxVal) }?.value
                    ?: throw PythonRuntimeException("Ключ '${PyStdlib.reprString(idxVal)}' не найден в словаре")
            }
            is PyList -> {
                val i = normalizeIndex(PyStdlib.asInt(idxVal), target.items.size)
                target.items[i]
            }
            is PyTuple -> {
                val i = normalizeIndex(PyStdlib.asInt(idxVal), target.items.size)
                target.items[i]
            }
            is PyString -> {
                val i = normalizeIndex(PyStdlib.asInt(idxVal), target.value.length)
                PyString(target.value[i].toString())
            }
            is PyArray -> {
                val i = normalizeIndex(PyStdlib.asInt(idxVal), target.data.size)
                PyFloat(target.data[i])
            }
            else -> throw PythonRuntimeException("Индексирование не поддерживается для ${PyStdlib.typeName(target)}")
        }
    }

    private fun normalizeIndex(raw: Int, size: Int): Int {
        val idx = if (raw < 0) size + raw else raw
        if (idx !in 0 until size) throw PythonRuntimeException("Индекс $raw вне границ ($size)")
        return idx
    }

    private fun resolveSliceBounds(size: Int, rawStart: Int?, rawStop: Int?, step: Int): Pair<Int, Int> {
        val start = if (rawStart == null) {
            if (step > 0) 0 else size - 1
        } else {
            val s = if (rawStart < 0) size + rawStart else rawStart
            if (step > 0) s.coerceIn(0, size) else s.coerceIn(-1, size - 1)
        }
        val stop = if (rawStop == null) {
            if (step > 0) size else -1
        } else {
            val e = if (rawStop < 0) size + rawStop else rawStop
            if (step > 0) e.coerceIn(0, size) else e.coerceIn(-1, size - 1)
        }
        return start to stop
    }

    private fun collectSliceIndices(start: Int, stop: Int, step: Int): List<Int> {
        val out = mutableListOf<Int>()
        var i = start
        if (step > 0) {
            while (i < stop) {
                out.add(i)
                i += step
            }
        } else {
            while (i > stop) {
                out.add(i)
                i += step
            }
        }
        return out
    }

    companion object {
        fun execute(source: String, beforeStepCheck: (() -> Unit)? = null): PlotCanvasState {
            return PythonInterpreter(beforeStepCheck).run(source)
        }
    }
}
