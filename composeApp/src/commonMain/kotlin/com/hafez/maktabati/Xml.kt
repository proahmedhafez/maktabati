package com.hafez.maktabati

class XmlNode(val name: String, val attributes: Map<String, String> = emptyMap()) {
    val children = mutableListOf<XmlNode>()
    private val textBuilder = StringBuilder()

    val text: String get() = textBuilder.toString()
    fun appendText(value: String) { textBuilder.append(value) }

    fun child(name: String): XmlNode? = children.firstOrNull { it.name.equals(name, ignoreCase = true) }
    fun childrenNamed(name: String): List<XmlNode> =
        children.filter { it.name.equals(name, ignoreCase = true) }

    fun attr(name: String): String? {
        attributes[name]?.let { return it }
        for ((k, v) in attributes) if (k.equals(name, ignoreCase = true)) return v
        return null
    }

    fun descendants(name: String): List<XmlNode> {
        val out = mutableListOf<XmlNode>()
        fun walk(node: XmlNode) {
            for (c in node.children) {
                if (c.name.equals(name, ignoreCase = true)) out.add(c)
                walk(c)
            }
        }
        walk(this)
        return out
    }

    fun textContent(): String {
        val sb = StringBuilder()
        fun walk(node: XmlNode) {
            sb.append(node.text)
            for (c in node.children) walk(c)
        }
        walk(this)
        return sb.toString()
    }
}

fun parseXml(source: String): XmlNode {
    val root = XmlNode("#document")
    val stack = ArrayDeque<XmlNode>()
    stack.addLast(root)
    var i = 0
    val n = source.length
    while (i < n) {
        val lt = source.indexOf('<', i)
        if (lt < 0) {
            stack.last().appendText(unescapeXml(source.substring(i)))
            break
        }
        if (lt > i) stack.last().appendText(unescapeXml(source.substring(i, lt)))
        if (source.startsWith("<!--", lt)) {
            val end = source.indexOf("-->", lt)
            i = if (end < 0) n else end + 3
            continue
        }
        if (source.startsWith("<![CDATA[", lt)) {
            val end = source.indexOf("]]>", lt)
            if (end < 0) {
                stack.last().appendText(source.substring(lt + 9))
                i = n
            } else {
                stack.last().appendText(source.substring(lt + 9, end))
                i = end + 3
            }
            continue
        }
        if (source.startsWith("<?", lt)) {
            val end = source.indexOf("?>", lt)
            i = if (end < 0) n else end + 2
            continue
        }
        if (source.startsWith("<!", lt)) {
            val end = source.indexOf('>', lt)
            i = if (end < 0) n else end + 1
            continue
        }
        val gt = source.indexOf('>', lt)
        if (gt < 0) break
        var tag = source.substring(lt + 1, gt).trim()
        i = gt + 1
        if (tag.startsWith("/")) {
            val closing = tag.substring(1).trim().substringBefore(' ').substringBefore('\n').substringBefore('\t').substringBefore('/')
            while (stack.size > 1) {
                val top = stack.removeLast()
                if (top.name.equals(closing, ignoreCase = true)) break
            }
        } else {
            val selfClosing = tag.endsWith("/")
            if (selfClosing) tag = tag.dropLast(1).trim()
            val nameEnd = tag.indexOfFirst { it == ' ' || it == '\n' || it == '\t' || it == '\r' }
            val name = if (nameEnd < 0) tag else tag.substring(0, nameEnd)
            val rest = if (nameEnd < 0) "" else tag.substring(nameEnd)
            val node = XmlNode(name, parseAttributes(rest))
            stack.last().children.add(node)
            if (!selfClosing) stack.addLast(node)
        }
    }
    return root
}

private fun parseAttributes(source: String): Map<String, String> {
    if (source.isBlank()) return emptyMap()
    val map = mutableMapOf<String, String>()
    var i = 0
    val n = source.length
    while (i < n) {
        while (i < n && source[i].isWhitespace()) i++
        val nameStart = i
        while (i < n && !source[i].isWhitespace() && source[i] != '=') i++
        if (i <= nameStart) break
        val name = source.substring(nameStart, i)
        while (i < n && source[i].isWhitespace()) i++
        if (i < n && source[i] == '=') {
            i++
            while (i < n && source[i].isWhitespace()) i++
            if (i < n && (source[i] == '"' || source[i] == '\'')) {
                val quote = source[i]
                i++
                val valueStart = i
                while (i < n && source[i] != quote) i++
                map[name] = unescapeXml(source.substring(valueStart, i))
                i++
            } else {
                val valueStart = i
                while (i < n && !source[i].isWhitespace()) i++
                map[name] = unescapeXml(source.substring(valueStart, i))
            }
        }
    }
    return map
}

fun unescapeXml(source: String): String {
    if (source.indexOf('&') < 0) return source
    val sb = StringBuilder(source.length)
    var i = 0
    while (i < source.length) {
        val c = source[i]
        if (c == '&') {
            val end = source.indexOf(';', i)
            if (end > i && end - i < 10) {
                val entity = source.substring(i + 1, end)
                val replacement = when {
                    entity == "amp" -> "&"
                    entity == "lt" -> "<"
                    entity == "gt" -> ">"
                    entity == "quot" -> "\""
                    entity == "apos" -> "'"
                    entity == "nbsp" -> " "
                    entity.startsWith("#x") || entity.startsWith("#X") ->
                        entity.substring(2).toIntOrNull(16)?.let { codePointToString(it) }
                    entity.startsWith("#") ->
                        entity.substring(1).toIntOrNull()?.let { codePointToString(it) }
                    else -> null
                }
                if (replacement != null) {
                    sb.append(replacement)
                    i = end + 1
                    continue
                }
            }
        }
        sb.append(c)
        i++
    }
    return sb.toString()
}

fun codePointToString(codePoint: Int): String = codePoint.toChar().toString()

fun urlDecode(value: String): String {
    if (value.indexOf('%') < 0) return value
    val bytes = mutableListOf<Byte>()
    var i = 0
    while (i < value.length) {
        val c = value[i]
        if (c == '%' && i + 2 < value.length) {
            val hex = value.substring(i + 1, i + 3)
            val v = hex.toIntOrNull(16)
            if (v != null) {
                bytes.add(v.toByte())
                i += 3
                continue
            }
        }
        for (b in c.toString().encodeToByteArray()) bytes.add(b)
        i++
    }
    return bytes.toByteArray().decodeToString()
}

fun resolvePath(baseDir: String, href: String): String {
    val cleanHref = urlDecode(href.substringBefore('#')).trim()
    if (cleanHref.startsWith("/")) return cleanHref.drop(1)
    val parts = mutableListOf<String>()
    for (p in baseDir.split('/')) if (p.isNotEmpty() && p != ".") parts.add(p)
    for (p in cleanHref.split('/')) {
        when (p) {
            "", "." -> {}
            ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1)
            else -> parts.add(p)
        }
    }
    return parts.joinToString("/")
}

fun dirOf(path: String): String {
    val idx = path.lastIndexOf('/')
    return if (idx < 0) "" else path.substring(0, idx)
}
