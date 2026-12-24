package com.example.data.python

enum class PyTokType {
    NEWLINE, INDENT, DEDENT, EOF,
    IDENT, NUMBER_INT, NUMBER_FLOAT, STRING, FSTRING,
    OP, PUNCT
}

data class PyToken(
    val type: PyTokType,
    val lexeme: String,
    val line: Int
)

class PythonSyntaxException(message: String) : RuntimeException(message)

object PythonLexer {
    private val TWO_CHAR_OPS = setOf(
        "**", "//", "==", "!=", "<=", ">=", "+=", "-=", "*=", "/=", "%=", "->"
    )
    private val THREE_CHAR_OPS = setOf("**=", "//=")
    private val SINGLE_OPS = setOf('+', '-', '*', '/', '%', '=', '<', '>', '&', '|', '^', '~')
    private val PUNCT_CHARS = setOf('(', ')', '[', ']', '{', '}', ',', ':', '.', ';', '@')

    fun tokenize(source: String): List<PyToken> {
        val clean = source.replace("\r\n", "\n").replace("\r", "\n")
        val tokens = mutableListOf<PyToken>()
        val indentStack = ArrayDeque<Int>()
        indentStack.addLast(0)

        var i = 0
        var line = 1
        var bracketDepth = 0
        var atLineStart = true
        val n = clean.length

        while (i < n) {
            if (atLineStart && bracketDepth == 0) {
                var indent = 0
                var j = i
                while (j < n && (clean[j] == ' ' || clean[j] == '\t')) {
                    indent += if (clean[j] == '\t') 4 else 1
                    j++
                }
                if (j >= n) {
                    i = j
                    break
                }
                if (clean[j] == '\n') {
                    i = j + 1
                    line++
                    continue
                }
                if (clean[j] == '#') {
                    while (j < n && clean[j] != '\n') j++
                    i = if (j < n) j + 1 else j
                    if (j < n) line++
                    continue
                }
                i = j
                val top = indentStack.last()
                if (indent > top) {
                    indentStack.addLast(indent)
                    tokens.add(PyToken(PyTokType.INDENT, "", line))
                } else if (indent < top) {
                    while (indentStack.size > 1 && indent < indentStack.last()) {
                        indentStack.removeLast()
                        tokens.add(PyToken(PyTokType.DEDENT, "", line))
                    }
                    if (indent != indentStack.last()) {
                        throw PythonSyntaxException("Неверный отступ на строке $line")
                    }
                }
                atLineStart = false
                continue
            }

            val ch = clean[i]
            if (ch == ' ' || ch == '\t') {
                i++
                continue
            }
            if (ch == '\\' && i + 1 < n && clean[i + 1] == '\n') {
                i += 2
                line++
                continue
            }
            if (ch == '#') {
                while (i < n && clean[i] != '\n') i++
                continue
            }
            if (ch == '\n') {
                if (bracketDepth == 0) {
                    if (tokens.lastOrNull()?.type != PyTokType.NEWLINE &&
                        tokens.lastOrNull()?.type != PyTokType.INDENT &&
                        tokens.lastOrNull()?.type != PyTokType.DEDENT
                    ) {
                        tokens.add(PyToken(PyTokType.NEWLINE, "\n", line))
                    }
                    atLineStart = true
                }
                i++
                line++
                continue
            }

            // String prefixes: f"", r"", rf"", fr""
            if ((ch == 'f' || ch == 'F' || ch == 'r' || ch == 'R') && i + 1 < n) {
                val c2 = clean[i + 1]
                if (c2 == '"' || c2 == '\'') {
                    val isF = ch == 'f' || ch == 'F'
                    val isRaw = ch == 'r' || ch == 'R'
                    val (str, nextIdx, linesAdd) = readString(clean, i + 1, isRaw, line)
                    tokens.add(PyToken(if (isF) PyTokType.FSTRING else PyTokType.STRING, str, line))
                    i = nextIdx
                    line += linesAdd
                    continue
                }
                if ((c2 == 'f' || c2 == 'F' || c2 == 'r' || c2 == 'R') && i + 2 < n &&
                    (clean[i + 2] == '"' || clean[i + 2] == '\'')
                ) {
                    val isF = ch == 'f' || ch == 'F' || c2 == 'f' || c2 == 'F'
                    val (str, nextIdx, linesAdd) = readString(clean, i + 2, isRaw = true, line)
                    tokens.add(PyToken(if (isF) PyTokType.FSTRING else PyTokType.STRING, str, line))
                    i = nextIdx
                    line += linesAdd
                    continue
                }
            }

            if (ch == '"' || ch == '\'') {
                val (str, nextIdx, linesAdd) = readString(clean, i, isRaw = false, line)
                tokens.add(PyToken(PyTokType.STRING, str, line))
                i = nextIdx
                line += linesAdd
                continue
            }

            if (ch.isDigit() || (ch == '.' && i + 1 < n && clean[i + 1].isDigit())) {
                val start = i
                var isFloat = false
                if (ch == '.') isFloat = true
                while (i < n && (clean[i].isDigit() || clean[i] == '_')) i++
                if (i < n && clean[i] == '.') {
                    isFloat = true
                    i++
                    while (i < n && (clean[i].isDigit() || clean[i] == '_')) i++
                }
                if (i < n && (clean[i] == 'e' || clean[i] == 'E')) {
                    isFloat = true
                    i++
                    if (i < n && (clean[i] == '+' || clean[i] == '-')) i++
                    while (i < n && (clean[i].isDigit() || clean[i] == '_')) i++
                }
                val numText = clean.substring(start, i).replace("_", "")
                tokens.add(
                    PyToken(
                        if (isFloat) PyTokType.NUMBER_FLOAT else PyTokType.NUMBER_INT,
                        numText,
                        line
                    )
                )
                continue
            }

            if (ch.isLetter() || ch == '_') {
                val start = i
                while (i < n && (clean[i].isLetterOrDigit() || clean[i] == '_')) i++
                tokens.add(PyToken(PyTokType.IDENT, clean.substring(start, i), line))
                continue
            }

            if (i + 2 < n && clean.substring(i, i + 3) in THREE_CHAR_OPS) {
                tokens.add(PyToken(PyTokType.OP, clean.substring(i, i + 3), line))
                i += 3
                continue
            }

            if (i + 1 < n && clean.substring(i, i + 2) in TWO_CHAR_OPS) {
                tokens.add(PyToken(PyTokType.OP, clean.substring(i, i + 2), line))
                i += 2
                continue
            }

            if (ch in SINGLE_OPS) {
                tokens.add(PyToken(PyTokType.OP, ch.toString(), line))
                i++
                continue
            }

            if (ch in PUNCT_CHARS) {
                if (ch == '(' || ch == '[' || ch == '{') bracketDepth++
                if ((ch == ')' || ch == ']' || ch == '}') && bracketDepth > 0) bracketDepth--
                tokens.add(PyToken(PyTokType.PUNCT, ch.toString(), line))
                i++
                continue
            }

            // Skip stray non-ASCII decoration or unknown punctuation safely
            i++
        }

        if (tokens.isNotEmpty() &&
            tokens.last().type != PyTokType.NEWLINE &&
            tokens.last().type != PyTokType.DEDENT
        ) {
            tokens.add(PyToken(PyTokType.NEWLINE, "\n", line))
        }
        while (indentStack.size > 1) {
            indentStack.removeLast()
            tokens.add(PyToken(PyTokType.DEDENT, "", line))
        }
        tokens.add(PyToken(PyTokType.EOF, "", line))
        return tokens
    }

    private fun readString(src: String, quoteIdx: Int, isRaw: Boolean, startLine: Int): Triple<String, Int, Int> {
        val quoteChar = src[quoteIdx]
        val isTriple = quoteIdx + 2 < src.length && src[quoteIdx + 1] == quoteChar && src[quoteIdx + 2] == quoteChar
        var i = quoteIdx + if (isTriple) 3 else 1
        var linesAdded = 0
        val sb = StringBuilder()

        while (i < src.length) {
            val ch = src[i]
            if (isTriple) {
                if (ch == quoteChar && i + 2 < src.length && src[i + 1] == quoteChar && src[i + 2] == quoteChar) {
                    return Triple(sb.toString(), i + 3, linesAdded)
                }
            } else {
                if (ch == quoteChar) {
                    return Triple(sb.toString(), i + 1, linesAdded)
                }
                if (ch == '\n') {
                    throw PythonSyntaxException("Незакрытая строка на строке ${startLine + linesAdded}")
                }
            }

            if (ch == '\n') linesAdded++

            if (ch == '\\' && !isRaw && i + 1 < src.length) {
                val esc = src[i + 1]
                when (esc) {
                    'n' -> { sb.append('\n'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    '\\' -> { sb.append('\\'); i += 2 }
                    '\'' -> { sb.append('\''); i += 2 }
                    '"' -> { sb.append('"'); i += 2 }
                    '\n' -> { linesAdded++; i += 2 }
                    else -> { sb.append(ch); sb.append(esc); i += 2 }
                }
            } else {
                sb.append(ch)
                i++
            }
        }
        throw PythonSyntaxException("Незакрытая строка в конце скрипта")
    }
}
