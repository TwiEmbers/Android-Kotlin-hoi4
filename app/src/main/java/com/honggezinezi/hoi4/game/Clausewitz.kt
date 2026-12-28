package com.honggezinezi.hoi4.game

/**
 * Clausewitz / Jomini 脚本文本解析器。
 *
 * 支持：
 * - key = value
 * - key = { ... }
 * - 块内的裸 token 列表（如 provinces = { 3838 9851 }）
 * - 比较符（> < >= <= !=）作为 entry.op
 * - 注释、BOM、引号字符串、@变量名
 *
 * 这只是语法层；触发器/效果解释器会在后续模块中基于 CwBlock 实现。
 */
sealed class CwValue

data class CwAtom(val text: String, val quoted: Boolean = false) : CwValue()

class CwBlock(val entries: List<CwEntry>) : CwValue() {
    fun firstEntry(key: String): CwEntry? = entries.firstOrNull { it.key == key }

    fun firstBlock(key: String): CwBlock? =
        firstEntry(key)?.value as? CwBlock

    fun blocks(key: String): List<CwBlock> =
        entries.filter { it.key == key }.mapNotNull { it.value as? CwBlock }

    fun firstString(key: String): String? =
        (firstEntry(key)?.value as? CwAtom)?.text

    fun strings(key: String): List<String> =
        entries.filter { it.key == key }.mapNotNull { (it.value as? CwAtom)?.text }

    /** 块内没有等号的裸 token，例如 provinces = { 1 2 3 } */
    fun bareTokens(): List<String> =
        entries.filter { it.op == null }.map { it.key }

    fun boolean(key: String): Boolean? = when (firstString(key)) {
        "yes" -> true
        "no" -> false
        else -> null
    }

    fun int(key: String): Int? = firstString(key)?.toIntOrNull()

    fun float(key: String): Float? = firstString(key)?.toFloatOrNull()
}

data class CwEntry(
    val key: String,
    val value: CwValue?,
    val op: String? = null
)

object Clausewitz {
    private val tokenRegex = Regex("\"[^\"\\\\]*(?:\\\\.[^\"\\\\]*)*\"|[{}]|>=|<=|!=|==|[=<>]|[^\\s{}=<>!]+")
    private val commentRegex = Regex("\"[^\"\\\\]*(?:\\\\.[^\"\\\\]*)*\"|#[^\\n]*")

    fun parse(text: String): CwBlock {
        val cleaned = stripComments(text.trimStart('\uFEFF'))
        val tokens = tokenRegex.findAll(cleaned).map { it.value }.toList()
        var index = 0
        val result = parseBlock(tokens, index)
        return result.first
    }

    private fun stripComments(text: String): String =
        commentRegex.replace(text) { m ->
            if (m.value.startsWith("\"")) m.value else ""
        }

    private fun parseBlock(tokens: List<String>, start: Int): Pair<CwBlock, Int> {
        val entries = ArrayList<CwEntry>()
        var i = start
        while (i < tokens.size) {
            val tok = tokens[i]
            if (tok == "}") return CwBlock(entries) to (i + 1)
            if (tok == "{" || tok == "=" || tok == ">" || tok == "<" || tok == ">=" ||
                tok == "<=" || tok == "!=" || tok == "=="
            ) {
                i++
                continue
            }
            val key = unquote(tok)
            i++
            if (i < tokens.size && tokens[i] in OPERATORS) {
                val op = tokens[i]
                i++
                if (i >= tokens.size) {
                    entries.add(CwEntry(key, null, op))
                    break
                }
                val valueTok = tokens[i]
                if (valueTok == "{") {
                    val (block, next) = parseBlock(tokens, i + 1)
                    entries.add(CwEntry(key, block, op))
                    i = next
                } else {
                    entries.add(CwEntry(key, atom(valueTok), op))
                    i++
                }
            } else {
                entries.add(CwEntry(key, null, null))
            }
        }
        return CwBlock(entries) to i
    }

    private fun atom(tok: String): CwAtom =
        if (tok.length >= 2 && tok.startsWith("\"") && tok.endsWith("\"")) {
            CwAtom(tok.substring(1, tok.length - 1).replace("\\\"", "\"").replace("\\\\", "\\"), true)
        } else {
            CwAtom(tok, false)
        }

    private fun unquote(tok: String): String =
        if (tok.length >= 2 && tok.startsWith("\"") && tok.endsWith("\"")) {
            tok.substring(1, tok.length - 1)
        } else {
            tok
        }

    private val OPERATORS = setOf("=", ">", "<", ">=", "<=", "!=", "==")
}
