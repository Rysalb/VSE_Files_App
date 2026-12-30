package com.vse.files.domain

/**
 * Pure-Kotlin, zero-dependency, XXE-safe streaming XML tokenizer for OOXML files.
 * Works identically on JVM unit tests and Android ART with O(depth) memory.
 */
sealed class XmlToken {
    data class StartTag(
        val name: String,
        val localName: String,
        val attributes: Map<String, String>,
        val isSelfClosing: Boolean
    ) : XmlToken()

    data class EndTag(val name: String, val localName: String) : XmlToken()
    data class Text(val content: String) : XmlToken()
}

object MiniXmlPull {

    fun parse(xml: String): List<XmlToken> {
        val out = ArrayList<XmlToken>(256)
        parseStreaming(xml) { out.add(it) }
        return out
    }

    inline fun parseStreaming(xml: String, onToken: (XmlToken) -> Unit) {
        val len = xml.length
        var i = 0
        // Skip optional UTF-8 BOM
        if (len > 0 && xml[0] == '\uFEFF') i = 1

        while (i < len) {
            val lt = xml.indexOf('<', i)
            if (lt < 0) {
                if (i < len) {
                    val text = decodeEntities(xml.substring(i))
                    if (text.isNotEmpty()) onToken(XmlToken.Text(text))
                }
                break
            }

            if (lt > i) {
                val text = decodeEntities(xml.substring(i, lt))
                if (text.isNotEmpty()) onToken(XmlToken.Text(text))
            }

            // Processing instruction <?...?>
            if (lt + 1 < len && xml[lt + 1] == '?') {
                val end = xml.indexOf("?>", lt + 2)
                i = if (end < 0) len else end + 2
                continue
            }

            // Comment <!--...--> or CDATA <![CDATA[...]]> or DOCTYPE <!...>
            if (lt + 1 < len && xml[lt + 1] == '!') {
                if (xml.startsWith("<!--", lt)) {
                    val end = xml.indexOf("-->", lt + 4)
                    i = if (end < 0) len else end + 3
                    continue
                }
                if (xml.startsWith("<![CDATA[", lt)) {
                    val end = xml.indexOf("]]>", lt + 9)
                    if (end < 0) {
                        onToken(XmlToken.Text(xml.substring(lt + 9)))
                        break
                    } else {
                        onToken(XmlToken.Text(xml.substring(lt + 9, end)))
                        i = end + 3
                        continue
                    }
                }
                // Ignore DOCTYPE/ENTITY cleanly (XXE safe), including nested [...] internal subsets
                i = skipBangDeclaration(xml, lt + 2)
                continue
            }

            // Find closing '>' outside quoted attribute values
            val gt = findTagEnd(xml, lt + 1)
            if (gt < 0) break

            val rawTag = xml.substring(lt + 1, gt).trim()
            i = gt + 1
            if (rawTag.isEmpty()) continue

            if (rawTag.startsWith("/")) {
                val name = rawTag.substring(1).trim()
                onToken(XmlToken.EndTag(name = name, localName = localOf(name)))
            } else {
                val selfClosing = rawTag.endsWith("/")
                val body = if (selfClosing) rawTag.dropLast(1).trim() else rawTag
                val spaceIdx = body.indexOfFirst { it.isWhitespace() }
                val name = if (spaceIdx < 0) body else body.substring(0, spaceIdx)
                val attrs = if (spaceIdx < 0) emptyMap() else parseAttributes(body.substring(spaceIdx + 1))
                onToken(
                    XmlToken.StartTag(
                        name = name,
                        localName = localOf(name),
                        attributes = attrs,
                        isSelfClosing = selfClosing
                    )
                )
            }
        }
    }

    fun findTagEnd(xml: String, start: Int): Int {
        var i = start
        var quote: Char? = null
        while (i < xml.length) {
            val ch = xml[i]
            if (quote != null) {
                if (ch == quote) quote = null
            } else {
                if (ch == '"' || ch == '\'') {
                    quote = ch
                } else if (ch == '>') {
                    return i
                }
            }
            i++
        }
        return -1
    }

    fun skipBangDeclaration(xml: String, start: Int): Int {
        var i = start
        var bracketDepth = 0
        var quote: Char? = null
        while (i < xml.length) {
            val ch = xml[i]
            if (quote != null) {
                if (ch == quote) quote = null
            } else {
                when (ch) {
                    '"', '\'' -> quote = ch
                    '[' -> bracketDepth++
                    ']' -> if (bracketDepth > 0) bracketDepth--
                    '>' -> if (bracketDepth == 0) return i + 1
                }
            }
            i++
        }
        return xml.length
    }

    fun parseAttributes(input: String): Map<String, String> {
        val map = LinkedHashMap<String, String>(4)
        var i = 0
        val n = input.length
        while (i < n) {
            while (i < n && input[i].isWhitespace()) i++
            if (i >= n) break
            val eq = input.indexOf('=', i)
            if (eq < 0) break
            val key = input.substring(i, eq).trim()
            i = eq + 1
            while (i < n && input[i].isWhitespace()) i++
            if (i >= n) break
            val q = input[i]
            val value: String
            if (q == '"' || q == '\'') {
                i++
                val close = input.indexOf(q, i)
                if (close < 0) {
                    value = input.substring(i)
                    i = n
                } else {
                    value = decodeEntities(input.substring(i, close))
                    i = close + 1
                }
            } else {
                val nextWs = input.indexOfFirstFrom(i) { it.isWhitespace() }
                if (nextWs < 0) {
                    value = decodeEntities(input.substring(i))
                    i = n
                } else {
                    value = decodeEntities(input.substring(i, nextWs))
                    i = nextWs + 1
                }
            }
            if (key.isNotEmpty()) {
                map[key] = value
                val local = localOf(key)
                if (local != key && !map.containsKey(local)) {
                    map[local] = value
                }
            }
        }
        return map
    }

    private inline fun String.indexOfFirstFrom(start: Int, pred: (Char) -> Boolean): Int {
        for (idx in start until length) {
            if (pred(this[idx])) return idx
        }
        return -1
    }

    fun localOf(name: String): String {
        val colon = name.indexOf(':')
        return if (colon >= 0 && colon + 1 < name.length) name.substring(colon + 1) else name
    }

    fun decodeEntities(text: String): String {
        if ('&' !in text) return text
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '&') {
                val semi = text.indexOf(';', i + 1)
                if (semi in (i + 2)..(i + 12)) {
                    val entity = text.substring(i + 1, semi)
                    val decoded = when {
                        entity == "amp" -> "&"
                        entity == "lt" -> "<"
                        entity == "gt" -> ">"
                        entity == "quot" -> "\""
                        entity == "apos" -> "'"
                        entity.startsWith("#x") || entity.startsWith("#X") -> {
                            entity.substring(2).toIntOrNull(16)?.let { code ->
                                if (code in 1..0x10FFFF) String(Character.toChars(code)) else null
                            }
                        }
                        entity.startsWith("#") -> {
                            entity.substring(1).toIntOrNull(10)?.let { code ->
                                if (code in 1..0x10FFFF) String(Character.toChars(code)) else null
                            }
                        }
                        else -> null
                    }
                    if (decoded != null) {
                        sb.append(decoded)
                        i = semi + 1
                        continue
                    }
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }
}
