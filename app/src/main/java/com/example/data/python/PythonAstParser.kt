package com.example.data.python

sealed class PyStmt {
    data class ExprStmt(val expr: PyExpr) : PyStmt()
    data class Assign(val targets: List<PyExpr>, val value: PyExpr) : PyStmt()
    data class AugAssign(val target: PyExpr, val op: String, val value: PyExpr) : PyStmt()
    data class If(val branches: List<Pair<PyExpr, List<PyStmt>>>, val elseBody: List<PyStmt>) : PyStmt()
    data class For(val target: PyExpr, val iterable: PyExpr, val body: List<PyStmt>) : PyStmt()
    data class While(val cond: PyExpr, val body: List<PyStmt>) : PyStmt()
    data class Def(val name: String, val params: List<PyParam>, val body: List<PyStmt>) : PyStmt()
    data class Return(val value: PyExpr?) : PyStmt()
    data object Break : PyStmt()
    data object Continue : PyStmt()
    data object Pass : PyStmt()
    data class Import(val items: List<Pair<String, String?>>) : PyStmt() // moduleName to alias
    data class FromImport(val moduleName: String, val names: List<Pair<String, String?>>) : PyStmt()
    data class TryExcept(val tryBody: List<PyStmt>, val exceptBody: List<PyStmt>) : PyStmt()
}

data class PyParam(
    val name: String,
    val defaultExpr: PyExpr? = null,
    val isVarArg: Boolean = false,
    val isKwArg: Boolean = false
)

data class PyCallArg(
    val name: String? = null,
    val expr: PyExpr,
    val isStar: Boolean = false,
    val isDoubleStar: Boolean = false
)

data class PyCompClause(
    val target: PyExpr,
    val iterable: PyExpr,
    val conditions: List<PyExpr>
)

sealed class PyExpr {
    data object NoneLit : PyExpr()
    data class BoolLit(val value: Boolean) : PyExpr()
    data class IntLit(val value: Long) : PyExpr()
    data class FloatLit(val value: Double) : PyExpr()
    data class StrLit(val value: String) : PyExpr()
    data class FStrLit(val template: String) : PyExpr()
    data class Name(val id: String) : PyExpr()
    data class ListExpr(val items: List<PyExpr>) : PyExpr()
    data class TupleExpr(val items: List<PyExpr>) : PyExpr()
    data class DictExpr(val entries: List<Pair<PyExpr, PyExpr>>) : PyExpr()
    data class SetExpr(val items: List<PyExpr>) : PyExpr()
    data class ListComp(val element: PyExpr, val clauses: List<PyCompClause>) : PyExpr()
    data class UnaryOp(val op: String, val operand: PyExpr) : PyExpr()
    data class BinOp(val left: PyExpr, val op: String, val right: PyExpr) : PyExpr()
    data class Compare(val first: PyExpr, val pairs: List<Pair<String, PyExpr>>) : PyExpr()
    data class IfExp(val test: PyExpr, val body: PyExpr, val elseBody: PyExpr) : PyExpr()
    data class Subscript(val target: PyExpr, val index: PyExpr) : PyExpr()
    data class Slice(val start: PyExpr?, val stop: PyExpr?, val step: PyExpr?) : PyExpr()
    data class Attribute(val obj: PyExpr, val attr: String) : PyExpr()
    data class Call(val callee: PyExpr, val args: List<PyCallArg>) : PyExpr()
    data class Lambda(val params: List<PyParam>, val body: PyExpr) : PyExpr()
}

class PythonAstParser(private val tokens: List<PyToken>) {
    private var pos = 0

    private fun peek(offset: Int = 0): PyToken {
        val idx = (pos + offset).coerceAtMost(tokens.lastIndex)
        return tokens[idx]
    }

    private fun advance(): PyToken {
        val tok = peek()
        if (pos < tokens.lastIndex) pos++
        return tok
    }

    private fun check(type: PyTokType, lexeme: String? = null): Boolean {
        val t = peek()
        return t.type == type && (lexeme == null || t.lexeme == lexeme)
    }

    private fun match(type: PyTokType, lexeme: String? = null): Boolean {
        if (check(type, lexeme)) {
            advance()
            return true
        }
        return false
    }

    private fun expect(type: PyTokType, lexeme: String? = null, msg: String = "Ожидался токен"): PyToken {
        if (!check(type, lexeme)) {
            val got = peek()
            throw PythonSyntaxException("$msg (строка ${got.line}, получено '${got.lexeme}')")
        }
        return advance()
    }

    fun parseModule(): List<PyStmt> {
        val stmts = mutableListOf<PyStmt>()
        while (!check(PyTokType.EOF)) {
            while (match(PyTokType.NEWLINE)) { /* skip blanks */ }
            if (check(PyTokType.EOF)) break
            stmts.addAll(parseStatement())
        }
        return stmts
    }

    private fun parseBlock(): List<PyStmt> {
        if (!check(PyTokType.NEWLINE)) {
            return parseSimpleStatementLine()
        }
        while (match(PyTokType.NEWLINE)) { /* skip newlines */ }
        expect(PyTokType.INDENT, msg = "Ожидался отступ блока")
        val body = mutableListOf<PyStmt>()
        while (!check(PyTokType.DEDENT) && !check(PyTokType.EOF)) {
            while (match(PyTokType.NEWLINE)) { /* skip */ }
            if (check(PyTokType.DEDENT) || check(PyTokType.EOF)) break
            body.addAll(parseStatement())
        }
        match(PyTokType.DEDENT)
        return body
    }

    private fun parseStatement(): List<PyStmt> {
        val t = peek()
        if (t.type == PyTokType.IDENT) {
            when (t.lexeme) {
                "if" -> return listOf(parseIf())
                "for" -> return listOf(parseFor())
                "while" -> return listOf(parseWhile())
                "def" -> return listOf(parseDef())
                "try" -> return listOf(parseTry())
            }
        }
        return parseSimpleStatementLine()
    }

    private fun parseSimpleStatementLine(): List<PyStmt> {
        val stmts = mutableListOf<PyStmt>()
        stmts.add(parseSimpleStmt())
        while (match(PyTokType.PUNCT, ";")) {
            if (check(PyTokType.NEWLINE) || check(PyTokType.EOF) || check(PyTokType.DEDENT)) break
            stmts.add(parseSimpleStmt())
        }
        match(PyTokType.NEWLINE)
        return stmts
    }

    private fun parseSimpleStmt(): PyStmt {
        if (check(PyTokType.IDENT, "return")) {
            advance()
            val v = if (check(PyTokType.NEWLINE) || check(PyTokType.PUNCT, ";") || check(PyTokType.EOF)) {
                null
            } else {
                parseTupleOrExpr()
            }
            return PyStmt.Return(v)
        }
        if (match(PyTokType.IDENT, "break")) return PyStmt.Break
        if (match(PyTokType.IDENT, "continue")) return PyStmt.Continue
        if (match(PyTokType.IDENT, "pass")) return PyStmt.Pass
        if (match(PyTokType.IDENT, "import")) return parseImport()
        if (match(PyTokType.IDENT, "from")) return parseFromImport()

        val first = parseTupleOrExpr()
        val augOps = setOf("+=", "-=", "*=", "/=", "//=", "**=", "%=")
        if (peek().type == PyTokType.OP && peek().lexeme in augOps) {
            val op = advance().lexeme.dropLast(1)
            val rhs = parseTupleOrExpr()
            return PyStmt.AugAssign(first, op, rhs)
        }
        if (check(PyTokType.OP, "=")) {
            val targets = mutableListOf(first)
            while (match(PyTokType.OP, "=")) {
                val nextExpr = parseTupleOrExpr()
                if (check(PyTokType.OP, "=")) {
                    targets.add(nextExpr)
                } else {
                    return PyStmt.Assign(targets, nextExpr)
                }
            }
        }
        return PyStmt.ExprStmt(first)
    }

    private fun parseImport(): PyStmt.Import {
        val items = mutableListOf<Pair<String, String?>>()
        do {
            val modName = parseDottedName()
            val alias = if (match(PyTokType.IDENT, "as")) expect(PyTokType.IDENT).lexeme else null
            items.add(modName to alias)
        } while (match(PyTokType.PUNCT, ","))
        return PyStmt.Import(items)
    }

    private fun parseFromImport(): PyStmt.FromImport {
        val modName = parseDottedName()
        expect(PyTokType.IDENT, "import", "Ожидалось 'import'")
        val paren = match(PyTokType.PUNCT, "(")
        val names = mutableListOf<Pair<String, String?>>()
        if (match(PyTokType.OP, "*")) {
            names.add("*" to null)
        } else {
            while (true) {
                while (match(PyTokType.NEWLINE)) {}
                if (paren && check(PyTokType.PUNCT, ")")) break
                val id = expect(PyTokType.IDENT, msg = "Ожидалось имя импорта").lexeme
                val alias = if (match(PyTokType.IDENT, "as")) expect(PyTokType.IDENT).lexeme else null
                names.add(id to alias)
                while (match(PyTokType.NEWLINE)) {}
                if (!match(PyTokType.PUNCT, ",")) break
            }
        }
        if (paren) expect(PyTokType.PUNCT, ")")
        return PyStmt.FromImport(modName, names)
    }

    private fun parseDottedName(): String {
        val sb = StringBuilder(expect(PyTokType.IDENT, msg = "Ожидалось имя модуля").lexeme)
        while (match(PyTokType.PUNCT, ".")) {
            sb.append('.').append(expect(PyTokType.IDENT).lexeme)
        }
        return sb.toString()
    }

    private fun parseIf(): PyStmt.If {
        expect(PyTokType.IDENT, "if")
        val branches = mutableListOf<Pair<PyExpr, List<PyStmt>>>()
        val firstCond = parseExpr()
        expect(PyTokType.PUNCT, ":", "Ожидалось ':' после условия if")
        branches.add(firstCond to parseBlock())
        while (match(PyTokType.IDENT, "elif")) {
            val cond = parseExpr()
            expect(PyTokType.PUNCT, ":", "Ожидалось ':' после условия elif")
            branches.add(cond to parseBlock())
        }
        val elseBody = if (match(PyTokType.IDENT, "else")) {
            expect(PyTokType.PUNCT, ":", "Ожидалось ':' после else")
            parseBlock()
        } else emptyList()
        return PyStmt.If(branches, elseBody)
    }

    private fun parseFor(): PyStmt.For {
        expect(PyTokType.IDENT, "for")
        val target = parseTargetList()
        expect(PyTokType.IDENT, "in", "Ожидалось 'in' в цикле for")
        val iter = parseTupleOrExpr()
        expect(PyTokType.PUNCT, ":", "Ожидалось ':' после цикла for")
        val body = parseBlock()
        return PyStmt.For(target, iter, body)
    }

    private fun parseTargetList(): PyExpr {
        val first = parsePostfix()
        if (!check(PyTokType.PUNCT, ",")) return first
        val items = mutableListOf(first)
        while (match(PyTokType.PUNCT, ",")) {
            if (check(PyTokType.IDENT, "in") || check(PyTokType.PUNCT, ":")) break
            items.add(parsePostfix())
        }
        return PyExpr.TupleExpr(items)
    }

    private fun parseWhile(): PyStmt.While {
        expect(PyTokType.IDENT, "while")
        val cond = parseExpr()
        expect(PyTokType.PUNCT, ":")
        return PyStmt.While(cond, parseBlock())
    }

    private fun parseDef(): PyStmt.Def {
        expect(PyTokType.IDENT, "def")
        val name = expect(PyTokType.IDENT, msg = "Ожидалось имя функции").lexeme
        expect(PyTokType.PUNCT, "(")
        val params = parseParamList()
        expect(PyTokType.PUNCT, ")")
        if (match(PyTokType.OP, "->")) {
            parseExpr() // optional return type annotation
        }
        expect(PyTokType.PUNCT, ":")
        val body = parseBlock()
        return PyStmt.Def(name, params, body)
    }

    private fun parseParamList(): List<PyParam> {
        val params = mutableListOf<PyParam>()
        while (!check(PyTokType.PUNCT, ")") && !check(PyTokType.EOF)) {
            var isStar = false
            var isDblStar = false
            if (match(PyTokType.OP, "**")) {
                isDblStar = true
            } else if (match(PyTokType.OP, "*")) {
                isStar = true
            }
            val pname = expect(PyTokType.IDENT, msg = "Ожидалось имя параметра").lexeme
            if (match(PyTokType.PUNCT, ":")) {
                parseExpr() // skip type hint cleanly
            }
            val defVal = if (match(PyTokType.OP, "=")) parseExpr() else null
            params.add(PyParam(pname, defVal, isStar, isDblStar))
            if (!match(PyTokType.PUNCT, ",")) break
        }
        return params
    }

    private fun parseTry(): PyStmt.TryExcept {
        expect(PyTokType.IDENT, "try")
        expect(PyTokType.PUNCT, ":")
        val tryBody = parseBlock()
        var exceptBody: List<PyStmt> = emptyList()
        while (match(PyTokType.IDENT, "except")) {
            while (!check(PyTokType.PUNCT, ":") && !check(PyTokType.EOF)) advance()
            expect(PyTokType.PUNCT, ":")
            exceptBody = parseBlock()
        }
        if (match(PyTokType.IDENT, "finally")) {
            expect(PyTokType.PUNCT, ":")
            parseBlock()
        }
        return PyStmt.TryExcept(tryBody, exceptBody)
    }

    private fun parseTupleOrExpr(): PyExpr {
        val first = parseExpr()
        if (!check(PyTokType.PUNCT, ",")) return first
        val items = mutableListOf(first)
        while (match(PyTokType.PUNCT, ",")) {
            if (check(PyTokType.NEWLINE) || check(PyTokType.OP, "=") ||
                check(PyTokType.PUNCT, ")") || check(PyTokType.PUNCT, "]") ||
                check(PyTokType.PUNCT, ";") || check(PyTokType.EOF)
            ) break
            items.add(parseExpr())
        }
        return PyExpr.TupleExpr(items)
    }

    fun parseExpr(): PyExpr {
        if (check(PyTokType.IDENT, "lambda")) {
            advance()
            val params = mutableListOf<PyParam>()
            if (!check(PyTokType.PUNCT, ":")) {
                while (true) {
                    val pName = expect(PyTokType.IDENT).lexeme
                    val def = if (match(PyTokType.OP, "=")) parseOr() else null
                    params.add(PyParam(pName, def))
                    if (!match(PyTokType.PUNCT, ",")) break
                }
            }
            expect(PyTokType.PUNCT, ":")
            return PyExpr.Lambda(params, parseExpr())
        }
        val body = parseOr()
        if (match(PyTokType.IDENT, "if")) {
            val test = parseOr()
            expect(PyTokType.IDENT, "else", "Ожидалось 'else' в тернарном условии")
            val elseExpr = parseExpr()
            return PyExpr.IfExp(test, body, elseExpr)
        }
        return body
    }

    private fun parseOr(): PyExpr {
        var left = parseAnd()
        while (match(PyTokType.IDENT, "or")) {
            left = PyExpr.BinOp(left, "or", parseAnd())
        }
        return left
    }

    private fun parseAnd(): PyExpr {
        var left = parseNot()
        while (match(PyTokType.IDENT, "and")) {
            left = PyExpr.BinOp(left, "and", parseNot())
        }
        return left
    }

    private fun parseNot(): PyExpr {
        return if (match(PyTokType.IDENT, "not")) {
            PyExpr.UnaryOp("not", parseNot())
        } else {
            parseComparison()
        }
    }

    private fun parseComparison(): PyExpr {
        val first = parseBitOr()
        val pairs = mutableListOf<Pair<String, PyExpr>>()
        while (true) {
            val op = when {
                match(PyTokType.OP, "==") -> "=="
                match(PyTokType.OP, "!=") -> "!="
                match(PyTokType.OP, "<=") -> "<="
                match(PyTokType.OP, ">=") -> ">="
                match(PyTokType.OP, "<") -> "<"
                match(PyTokType.OP, ">") -> ">"
                match(PyTokType.IDENT, "in") -> "in"
                check(PyTokType.IDENT, "not") && peek(1).let { it.type == PyTokType.IDENT && it.lexeme == "in" } -> {
                    advance(); advance(); "not in"
                }
                check(PyTokType.IDENT, "is") -> {
                    advance()
                    if (match(PyTokType.IDENT, "not")) "is not" else "is"
                }
                else -> null
            } ?: break
            pairs.add(op to parseBitOr())
        }
        return if (pairs.isEmpty()) first else PyExpr.Compare(first, pairs)
    }

    private fun parseBitOr(): PyExpr {
        var left = parseBitXor()
        while (match(PyTokType.OP, "|")) left = PyExpr.BinOp(left, "|", parseBitXor())
        return left
    }

    private fun parseBitXor(): PyExpr {
        var left = parseBitAnd()
        while (match(PyTokType.OP, "^")) left = PyExpr.BinOp(left, "^", parseBitAnd())
        return left
    }

    private fun parseBitAnd(): PyExpr {
        var left = parseAddSub()
        while (match(PyTokType.OP, "&")) left = PyExpr.BinOp(left, "&", parseAddSub())
        return left
    }

    private fun parseAddSub(): PyExpr {
        var left = parseMulDiv()
        while (check(PyTokType.OP, "+") || check(PyTokType.OP, "-")) {
            val op = advance().lexeme
            left = PyExpr.BinOp(left, op, parseMulDiv())
        }
        return left
    }

    private fun parseMulDiv(): PyExpr {
        var left = parseUnary()
        while (check(PyTokType.OP, "*") || check(PyTokType.OP, "/") ||
            check(PyTokType.OP, "//") || check(PyTokType.OP, "%") || check(PyTokType.OP, "@")
        ) {
            val op = advance().lexeme
            left = PyExpr.BinOp(left, op, parseUnary())
        }
        return left
    }

    private fun parseUnary(): PyExpr {
        if (check(PyTokType.OP, "-") || check(PyTokType.OP, "+") || check(PyTokType.OP, "~")) {
            val op = advance().lexeme
            return PyExpr.UnaryOp(op, parseUnary())
        }
        return parsePower()
    }

    private fun parsePower(): PyExpr {
        val base = parsePostfix()
        if (match(PyTokType.OP, "**")) {
            return PyExpr.BinOp(base, "**", parseUnary())
        }
        return base
    }

    private fun parsePostfix(): PyExpr {
        var expr = parseAtom()
        while (true) {
            when {
                match(PyTokType.PUNCT, ".") -> {
                    val attr = expect(PyTokType.IDENT, msg = "Ожидалось имя атрибута").lexeme
                    expr = PyExpr.Attribute(expr, attr)
                }
                match(PyTokType.PUNCT, "(") -> {
                    val args = parseCallArgs()
                    expect(PyTokType.PUNCT, ")", "Ожидалась ')'")
                    expr = PyExpr.Call(expr, args)
                }
                match(PyTokType.PUNCT, "[") -> {
                    val index = parseSubscriptExpr()
                    expect(PyTokType.PUNCT, "]", "Ожидалась ']'")
                    expr = PyExpr.Subscript(expr, index)
                }
                else -> break
            }
        }
        return expr
    }

    private fun parseSingleSubscriptItem(): PyExpr {
        if (check(PyTokType.PUNCT, ":")) {
            advance()
            val stop = if (!check(PyTokType.PUNCT, ":") && !check(PyTokType.PUNCT, ",") && !check(PyTokType.PUNCT, "]")) {
                parseExpr()
            } else null
            val step = if (match(PyTokType.PUNCT, ":")) {
                if (!check(PyTokType.PUNCT, ",") && !check(PyTokType.PUNCT, "]")) parseExpr() else null
            } else null
            return PyExpr.Slice(null, stop, step)
        }
        val first = parseExpr()
        if (match(PyTokType.PUNCT, ":")) {
            val stop = if (!check(PyTokType.PUNCT, ":") && !check(PyTokType.PUNCT, ",") && !check(PyTokType.PUNCT, "]")) {
                parseExpr()
            } else null
            val step = if (match(PyTokType.PUNCT, ":")) {
                if (!check(PyTokType.PUNCT, ",") && !check(PyTokType.PUNCT, "]")) parseExpr() else null
            } else null
            return PyExpr.Slice(first, stop, step)
        }
        return first
    }

    private fun parseSubscriptExpr(): PyExpr {
        val first = parseSingleSubscriptItem()
        if (check(PyTokType.PUNCT, ",")) {
            val items = mutableListOf(first)
            while (match(PyTokType.PUNCT, ",")) {
                if (check(PyTokType.PUNCT, "]")) break
                items.add(parseSingleSubscriptItem())
            }
            return PyExpr.TupleExpr(items)
        }
        return first
    }

    private fun parseCallArgs(): List<PyCallArg> {
        val args = mutableListOf<PyCallArg>()
        if (check(PyTokType.PUNCT, ")")) return args

        // Handle generator expression passed as single argument: sum(x*x for x in xs)
        val firstSavedPos = pos
        while (!check(PyTokType.PUNCT, ")") && !check(PyTokType.EOF)) {
            when {
                match(PyTokType.OP, "**") -> args.add(PyCallArg(expr = parseExpr(), isDoubleStar = true))
                match(PyTokType.OP, "*") -> args.add(PyCallArg(expr = parseExpr(), isStar = true))
                peek().type == PyTokType.IDENT && peek(1).let { it.type == PyTokType.OP && it.lexeme == "=" } -> {
                    val kwName = advance().lexeme
                    advance() // =
                    args.add(PyCallArg(name = kwName, expr = parseExpr()))
                }
                else -> {
                    val valExpr = parseExpr()
                    if (args.isEmpty() && check(PyTokType.IDENT, "for")) {
                        val clauses = parseCompClauses()
                        return listOf(PyCallArg(expr = PyExpr.ListComp(valExpr, clauses)))
                    }
                    args.add(PyCallArg(expr = valExpr))
                }
            }
            if (!match(PyTokType.PUNCT, ",")) break
        }
        return args
    }

    private fun parseCompClauses(): List<PyCompClause> {
        val clauses = mutableListOf<PyCompClause>()
        while (match(PyTokType.IDENT, "for")) {
            val target = parseTargetList()
            expect(PyTokType.IDENT, "in")
            val iter = parseOr()
            val conds = mutableListOf<PyExpr>()
            while (match(PyTokType.IDENT, "if")) {
                conds.add(parseOr())
            }
            clauses.add(PyCompClause(target, iter, conds))
        }
        return clauses
    }

    private fun parseAtom(): PyExpr {
        val t = peek()
        return when (t.type) {
            PyTokType.NUMBER_INT -> {
                advance()
                PyExpr.IntLit(t.lexeme.toLongOrNull() ?: 0L)
            }
            PyTokType.NUMBER_FLOAT -> {
                advance()
                PyExpr.FloatLit(t.lexeme.toDoubleOrNull() ?: 0.0)
            }
            PyTokType.STRING -> {
                advance()
                // Implicit adjacent string concatenation in Python
                val sb = StringBuilder(t.lexeme)
                while (check(PyTokType.STRING)) sb.append(advance().lexeme)
                PyExpr.StrLit(sb.toString())
            }
            PyTokType.FSTRING -> {
                advance()
                PyExpr.FStrLit(t.lexeme)
            }
            PyTokType.IDENT -> {
                advance()
                when (t.lexeme) {
                    "True" -> PyExpr.BoolLit(true)
                    "False" -> PyExpr.BoolLit(false)
                    "None" -> PyExpr.NoneLit
                    else -> PyExpr.Name(t.lexeme)
                }
            }
            PyTokType.PUNCT -> when (t.lexeme) {
                "(" -> {
                    advance()
                    if (match(PyTokType.PUNCT, ")")) {
                        PyExpr.TupleExpr(emptyList())
                    } else {
                        val first = parseExpr()
                        if (check(PyTokType.IDENT, "for")) {
                            val clauses = parseCompClauses()
                            expect(PyTokType.PUNCT, ")")
                            PyExpr.ListComp(first, clauses)
                        } else if (match(PyTokType.PUNCT, ",")) {
                            val items = mutableListOf(first)
                            while (!check(PyTokType.PUNCT, ")") && !check(PyTokType.EOF)) {
                                items.add(parseExpr())
                                if (!match(PyTokType.PUNCT, ",")) break
                            }
                            expect(PyTokType.PUNCT, ")")
                            PyExpr.TupleExpr(items)
                        } else {
                            expect(PyTokType.PUNCT, ")")
                            first
                        }
                    }
                }
                "[" -> {
                    advance()
                    if (match(PyTokType.PUNCT, "]")) {
                        PyExpr.ListExpr(emptyList())
                    } else {
                        val first = parseExpr()
                        if (check(PyTokType.IDENT, "for")) {
                            val clauses = parseCompClauses()
                            expect(PyTokType.PUNCT, "]")
                            PyExpr.ListComp(first, clauses)
                        } else {
                            val items = mutableListOf(first)
                            while (match(PyTokType.PUNCT, ",")) {
                                if (check(PyTokType.PUNCT, "]")) break
                                items.add(parseExpr())
                            }
                            expect(PyTokType.PUNCT, "]")
                            PyExpr.ListExpr(items)
                        }
                    }
                }
                "{" -> {
                    advance()
                    if (match(PyTokType.PUNCT, "}")) {
                        PyExpr.DictExpr(emptyList())
                    } else {
                        val first = parseExpr()
                        if (match(PyTokType.PUNCT, ":")) {
                            val firstVal = parseExpr()
                            val entries = mutableListOf(first to firstVal)
                            while (match(PyTokType.PUNCT, ",")) {
                                if (check(PyTokType.PUNCT, "}")) break
                                val k = parseExpr()
                                expect(PyTokType.PUNCT, ":")
                                val v = parseExpr()
                                entries.add(k to v)
                            }
                            expect(PyTokType.PUNCT, "}")
                            PyExpr.DictExpr(entries)
                        } else {
                            val items = mutableListOf(first)
                            while (match(PyTokType.PUNCT, ",")) {
                                if (check(PyTokType.PUNCT, "}")) break
                                items.add(parseExpr())
                            }
                            expect(PyTokType.PUNCT, "}")
                            PyExpr.SetExpr(items)
                        }
                    }
                }
                else -> throw PythonSyntaxException("Неожиданный токен '${t.lexeme}' на строке ${t.line}")
            }
            else -> throw PythonSyntaxException("Неожиданный токен '${t.lexeme}' на строке ${t.line}")
        }
    }
}
