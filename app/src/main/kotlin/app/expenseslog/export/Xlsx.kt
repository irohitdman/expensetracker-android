package app.expenseslog.export

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * A small .xlsx writer and reader, enough for Kharcha's own export and for reading other apps'
 * spreadsheets. No library: an .xlsx is a zip of XML parts.
 */
object Xlsx {
    /** A cell: text, a number, or a date (Excel serial day number, shown as dd-mm-yyyy). */
    sealed class Cell {
        data class Text(val v: String) : Cell()
        data class Num(val v: Double, val money: Boolean = false) : Cell()
        data class Date(val serial: Double) : Cell()
    }

    class Sheet(val name: String, val rows: List<List<Cell?>>, val hidden: Boolean = false, val widths: List<Int> = emptyList())

    fun write(sheets: List<Sheet>, out: OutputStream) {
        ZipOutputStream(out).use { z ->
            fun put(name: String, xml: String) { z.putNextEntry(ZipEntry(name)); z.write(xml.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/>""")
                append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
                append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
                sheets.indices.forEach { append("""<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""") }
                append("</Types>")
            })
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
                sheets.forEachIndexed { i, s -> append("""<sheet name="${esc(s.name)}" sheetId="${i + 1}"${if (s.hidden) " state=\"hidden\"" else ""} r:id="rId${i + 1}"/>""") }
                append("</sheets></workbook>")
            })
            put("xl/_rels/workbook.xml.rels", buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                sheets.indices.forEach { append("""<Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""") }
                append("""<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            })
            // Styles: 0 normal, 1 bold header, 2 date dd-mm-yyyy, 3 ₹ amount.
            put("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="2"><numFmt numFmtId="164" formatCode="dd\-mm\-yyyy"/><numFmt numFmtId="165" formatCode="&quot;₹&quot;#,##0.00;[Red]\-&quot;₹&quot;#,##0.00"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border/></borders><cellStyleXfs count="1"><xf/></cellStyleXfs><cellXfs count="4"><xf/><xf fontId="1" applyFont="1"/><xf numFmtId="164" applyNumberFormat="1"/><xf numFmtId="165" applyNumberFormat="1"/></cellXfs></styleSheet>""")
            sheets.forEachIndexed { i, s -> put("xl/worksheets/sheet${i + 1}.xml", sheetXml(s)) }
        }
    }

    private fun sheetXml(s: Sheet) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        // Frozen header row.
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        if (s.widths.isNotEmpty()) { append("<cols>"); s.widths.forEachIndexed { i, w -> append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""") }; append("</cols>") }
        append("<sheetData>")
        s.rows.forEachIndexed { r, row ->
            append("""<row r="${r + 1}">""")
            row.forEachIndexed { c, cell ->
                val ref = col(c) + (r + 1)
                when (cell) {
                    null -> {}
                    is Cell.Text -> append("""<c r="$ref" t="inlineStr"${if (r == 0) " s=\"1\"" else ""}><is><t xml:space="preserve">${esc(cell.v)}</t></is></c>""")
                    is Cell.Num -> append("""<c r="$ref"${if (cell.money) " s=\"3\"" else ""}><v>${cell.v}</v></c>""")
                    is Cell.Date -> append("""<c r="$ref" s="2"><v>${cell.serial}</v></c>""")
                }
            }
            append("</row>")
        }
        append("</sheetData>")
        if (s.rows.isNotEmpty() && s.rows[0].isNotEmpty()) append("""<autoFilter ref="A1:${col(s.rows[0].size - 1)}${s.rows.size}"/>""")
        append("</worksheet>")
    }

    private fun col(i: Int): String { var n = i; var s = ""; do { s = ('A' + n % 26) + s; n = n / 26 - 1 } while (n >= 0); return s }
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .filter { it == '\t' || it == '\n' || it == '\r' || it >= ' ' }

    /** Reads every sheet as rows of plain strings (numbers as written in the file, dates as serials). */
    fun read(input: InputStream): Map<String, List<List<String>>> {
        // Read through the zip's central directory (ZipFile), not entry by entry: files saved by
        // Excel and other apps often leave sizes out of the local headers, which ZipInputStream rejects.
        val parts = HashMap<String, ByteArray>()
        val tmp = java.io.File.createTempFile("import", ".xlsx")
        try {
            tmp.outputStream().use { input.copyTo(it) }
            java.util.zip.ZipFile(tmp).use { z ->
                for (e in z.entries()) {
                    if (e.name.startsWith("xl/") || e.name.startsWith("[")) parts[e.name] = z.getInputStream(e).use { it.readBytes() }
                }
            }
        } finally { tmp.delete() }
        val shared = parts["xl/sharedStrings.xml"]?.let { sharedStrings(it) } ?: emptyList()
        // Sheet names, in workbook order, mapped to their part files.
        val rels = parts["xl/_rels/workbook.xml.rels"]?.let { relTargets(it) } ?: emptyMap()
        val names = parts["xl/workbook.xml"]?.let { workbookSheets(it) } ?: emptyList()
        val out = LinkedHashMap<String, List<List<String>>>()
        names.forEach { (name, rid) ->
            val target = rels[rid]?.removePrefix("/xl/")?.removePrefix("/") ?: return@forEach
            val bytes = parts["xl/$target"] ?: parts[target] ?: return@forEach
            out[name] = sheetRows(bytes, shared)
        }
        return out
    }

    private fun parser(b: ByteArray): XmlPullParser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false); setInput(b.inputStream(), "UTF-8")
    }

    private fun sharedStrings(b: ByteArray): List<String> {
        val p = parser(b); val list = ArrayList<String>(); var cur: StringBuilder? = null; var inT = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) { "si" -> cur = StringBuilder(); "t" -> inT = true }
                XmlPullParser.TEXT -> if (inT) cur?.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) { "t" -> inT = false; "si" -> { list.add(cur.toString()); cur = null } }
            }
        }
        return list
    }

    private fun relTargets(b: ByteArray): Map<String, String> {
        val p = parser(b); val m = HashMap<String, String>()
        while (p.next() != XmlPullParser.END_DOCUMENT) if (p.eventType == XmlPullParser.START_TAG && p.name == "Relationship") m[p.getAttributeValue(null, "Id")] = p.getAttributeValue(null, "Target")
        return m
    }

    private fun workbookSheets(b: ByteArray): List<Pair<String, String>> {
        val p = parser(b); val l = ArrayList<Pair<String, String>>()
        while (p.next() != XmlPullParser.END_DOCUMENT) if (p.eventType == XmlPullParser.START_TAG && p.name == "sheet") l.add(p.getAttributeValue(null, "name") to p.getAttributeValue(null, "r:id"))
        return l
    }

    private fun sheetRows(b: ByteArray, shared: List<String>): List<List<String>> {
        val p = parser(b); val rows = ArrayList<List<String>>()
        var row: MutableMap<Int, String>? = null; var colIdx = 0; var type: String? = null; val buf = StringBuilder(); var inV = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "row" -> row = HashMap()
                    "c" -> { colIdx = p.getAttributeValue(null, "r")?.let { refCol(it) } ?: (row?.size ?: 0); type = p.getAttributeValue(null, "t"); buf.setLength(0) }
                    "v", "t" -> inV = true
                }
                XmlPullParser.TEXT -> if (inV) buf.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "v", "t" -> inV = false
                    "c" -> row?.put(colIdx, if (type == "s") shared.getOrElse(buf.toString().trim().toIntOrNull() ?: -1) { "" } else buf.toString())
                    "row" -> { row?.let { r -> val n = (r.keys.maxOrNull() ?: -1) + 1; rows.add(List(n) { r[it] ?: "" }) }; row = null }
                }
            }
        }
        return rows
    }

    private fun refCol(ref: String): Int { var n = 0; for (ch in ref) { if (!ch.isLetter()) break; n = n * 26 + (ch.uppercaseChar() - 'A' + 1) }; return n - 1 }

    /** Excel day number for a date (1900 system). */
    fun serial(d: java.time.LocalDate): Double = (d.toEpochDay() + 25569).toDouble()
    fun fromSerial(v: Double): java.time.LocalDate = java.time.LocalDate.ofEpochDay(v.toLong() - 25569)
}
