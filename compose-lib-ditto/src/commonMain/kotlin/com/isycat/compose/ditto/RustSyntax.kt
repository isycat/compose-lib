package com.isycat.compose.ditto

private val KEYWORDS = setOf(
    "as", "async", "await", "break", "const", "continue", "crate", "dyn", "else", "enum", "extern", "false", "fn", "for", "if", "impl", "in",
    "let", "loop", "match", "mod", "move", "mut", "pub", "ref", "return", "self", "Self", "static", "struct", "super", "trait", "true", "type",
    "unsafe", "use", "where", "while",
)

private fun Char.inWord() = isLetterOrDigit() || this == '_'

/**
 * Rust's [Syntax], for a [CodeEditor]: well enough to read it by, from the words alone and whatever state [code] is in
 * while it is typed. What it means is the compiler's to say, so types are plain, as the names they are.
 */
public fun rustSyntax(code: String): List<CodeSpan> {
    val spans = mutableListOf<CodeSpan>()
    val parameters = mutableSetOf<String>()
    val locals = mutableSetOf<String>()
    var before = ""
    // Between `fn name` and its body, a name before a colon is a parameter.
    var signature = false
    var at = 0
    /** Where the text quoted from [from] by [quote] ends, or the text does. */
    fun quoted(from: Int, quote: Char, inLine: Boolean): Int {
        var end = from
        while (end < code.length && code[end] != quote && !(inLine && code[end] == '\n')) end += if (code[end] == '\\') 2 else 1
        return (if (code.getOrNull(end) == '\n') end else end + 1).coerceAtMost(code.length)
    }
    while (at < code.length) {
        val from = at
        val letter = code[at]
        val next = code.getOrNull(at + 1)
        if (letter.isWhitespace()) {
            at++
            continue
        }
        val syntax = when {
            letter == '/' && next == '/' -> {
                at = code.indexOf('\n', at).let { if (it < 0) code.length else it }
                Syntax.Comment
            }
            letter == '/' && next == '*' -> {
                at = code.indexOf("*/", at + 2).let { if (it < 0) code.length else it + 2 }
                Syntax.Comment
            }
            letter == '"' -> {
                at = quoted(at + 1, '"', inLine = false)
                Syntax.String
            }
            // One letter between quotes; a quote before a name alone is a lifetime.
            letter == '\'' && (next == '\\' || code.getOrNull(at + 2) == '\'') -> {
                at = quoted(at + 1, '\'', inLine = true)
                Syntax.String
            }
            letter == '#' && (next == '[' || next == '!') -> {
                var depth = 0
                do {
                    if (code[at] == '[') depth++ else if (code[at] == ']') depth--
                    at++
                } while (at < code.length && code[at] != '\n' && !(depth == 0 && code[at - 1] == ']'))
                Syntax.Annotation
            }
            letter in '0'..'9' -> {
                while (at < code.length && code[at].inWord()) at++
                Syntax.Number
            }
            letter.inWord() -> {
                while (at < code.length && code[at].inWord()) at++
                val word = code.substring(from, at)
                val follows = (at until code.length).firstOrNull { !code[it].isWhitespace() } ?: code.length
                val after = code.getOrNull(follows)
                val then = code.getOrNull(follows + 1)
                when {
                    word in KEYWORDS -> {
                        if (word == "fn") {
                            signature = true
                            parameters.clear()
                            locals.clear()
                        }
                        Syntax.Keyword
                    }
                    before == "fn" -> Syntax.Declaration
                    before == "." -> if (after == '(') Syntax.Function else Syntax.Field
                    signature && after == ':' && then != ':' -> Syntax.Parameter.also { parameters += word }
                    !signature && (before == "let" || before == "mut") -> Syntax.Local.also { locals += word }
                    word in locals -> Syntax.Local
                    word in parameters -> Syntax.Parameter
                    after == '(' || after == '!' && then != '=' -> Syntax.Function
                    else -> null
                }
            }
            else -> {
                if (letter == '{' || letter == ';') signature = false
                at++
                null
            }
        }
        before = code.substring(from, at)
        if (syntax != null) spans += CodeSpan(from until at, syntax)
    }
    return spans
}
