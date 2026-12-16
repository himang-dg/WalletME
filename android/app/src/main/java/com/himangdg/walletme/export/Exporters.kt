package com.himangdg.walletme.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.himangdg.walletme.data.TxRow
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.util.Dates
import com.himangdg.walletme.util.Money
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportData(
    val title: String,
    val rangeLabel: String,
    val rows: List<TxRow>,
    val owner: String
) {
    val income get() = rows.filter { it.tx.type == TxType.INCOME }.sumOf { it.tx.amount }
    val expense get() = rows.filter { it.tx.type == TxType.EXPENSE }.sumOf { it.tx.amount } + rows.sumOf { it.tx.fee }
    val byCategory: List<Pair<String, Double>>
        get() = rows.filter { it.tx.type == TxType.EXPENSE }
            .groupBy { it.categoryName ?: "Tanpa kategori" }
            .map { (k, v) -> k to v.sumOf { it.tx.amount } }
            .sortedByDescending { it.second }
}

fun typeLabel(t: Int) = when (t) {
    TxType.INCOME -> "Pemasukan"
    TxType.EXPENSE -> "Pengeluaran"
    TxType.TRANSFER -> "Transfer"
    TxType.DEBT_IN -> "Hutang/Piutang (masuk)"
    TxType.DEBT_OUT -> "Hutang/Piutang (keluar)"
    else -> "-"
}

private fun signedAmount(r: TxRow): Double = when (r.tx.type) {
    TxType.INCOME, TxType.DEBT_IN -> r.tx.amount
    TxType.TRANSFER -> r.tx.amount
    else -> -r.tx.amount
}

object CsvExporter {
    fun write(d: ExportData, out: OutputStream) {
        val sb = StringBuilder()
        sb.append('﻿')
        sb.append("Tanggal;Jam;Jenis;Kategori;Rekening;Ke Rekening;Nominal;Biaya Admin;Catatan\r\n")
        for (r in d.rows) {
            val cols = listOf(
                Dates.short(r.tx.date), Dates.time(r.tx.date), typeLabel(r.tx.type),
                r.categoryName ?: "", r.accountName ?: "", r.toAccountName ?: "",
                Money.format(signedAmount(r), withSymbol = false), Money.format(r.tx.fee, withSymbol = false), r.tx.note
            )
            sb.append(cols.joinToString(";") { "\"" + it.replace("\"", "\"\"").replace("\n", " ") + "\"" }).append("\r\n")
        }
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
    }
}

/** Penulis .xlsx minimal (Office Open XML) tanpa library tambahan. */
object XlsxExporter {
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .filter { it == '\t' || it == '\n' || it >= ' ' }

    private fun colName(i: Int): String {
        var n = i + 1; val sb = StringBuilder()
        while (n > 0) { val m = (n - 1) % 26; sb.insert(0, ('A' + m)); n = (n - 1) / 26 }
        return sb.toString()
    }

    private sealed interface Cell
    private data class S(val v: String, val style: Int = 0) : Cell
    private data class N(val v: Double, val style: Int = 2) : Cell

    private fun sheet(rows: List<List<Cell>>, widths: List<Int>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>")
        sb.append("<cols>")
        widths.forEachIndexed { i, w -> sb.append("<col min=\"${i + 1}\" max=\"${i + 1}\" width=\"$w\" customWidth=\"1\"/>") }
        sb.append("</cols><sheetData>")
        rows.forEachIndexed { ri, row ->
            sb.append("<row r=\"${ri + 1}\">")
            row.forEachIndexed { ci, c ->
                val ref = colName(ci) + (ri + 1)
                when (c) {
                    is S -> sb.append("<c r=\"$ref\" t=\"inlineStr\" s=\"${c.style}\"><is><t xml:space=\"preserve\">${esc(c.v)}</t></is></c>")
                    is N -> sb.append("<c r=\"$ref\" s=\"${c.style}\"><v>${c.v}</v></c>")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    fun write(d: ExportData, out: OutputStream) {
        val tx = mutableListOf<List<Cell>>()
        tx += listOf("Tanggal", "Jam", "Jenis", "Kategori", "Rekening", "Ke Rekening", "Nominal", "Biaya Admin", "Catatan").map { S(it, 1) }
        for (r in d.rows) {
            tx += listOf(
                S(Dates.short(r.tx.date)), S(Dates.time(r.tx.date)), S(typeLabel(r.tx.type)), S(r.categoryName ?: ""),
                S(r.accountName ?: ""), S(r.toAccountName ?: ""), N(signedAmount(r)), N(r.tx.fee), S(r.tx.note)
            )
        }
        val sum = mutableListOf<List<Cell>>()
        sum += listOf(S("Laporan ${d.title}", 1), S("", 1))
        sum += listOf(S("Periode"), S(d.rangeLabel))
        sum += listOf(S("Total Pemasukan"), N(d.income))
        sum += listOf(S("Total Pengeluaran"), N(d.expense))
        sum += listOf(S("Selisih"), N(d.income - d.expense))
        sum += listOf(S(""), S(""))
        sum += listOf(S("Pengeluaran per Kategori", 1), S("Total", 1))
        d.byCategory.forEach { (k, v) -> sum += listOf(S(k), N(v)) }

        val styles = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="1"><numFmt numFmtId="164" formatCode="#,##0.##"/></numFmts>
<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font></fonts>
<fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF0F766E"/><bgColor indexed="64"/></patternFill></fill></fills>
<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="3"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/><xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/></cellXfs>
</styleSheet>"""

        ZipOutputStream(out).use { z ->
            fun put(name: String, content: String) { z.putNextEntry(ZipEntry(name)); z.write(content.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>""")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Transaksi" sheetId="1" r:id="rId1"/><sheet name="Ringkasan" sheetId="2" r:id="rId2"/></sheets></workbook>""")
            put("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            put("xl/styles.xml", styles)
            put("xl/worksheets/sheet1.xml", sheet(tx, listOf(14, 7, 14, 22, 18, 18, 16, 12, 40)))
            put("xl/worksheets/sheet2.xml", sheet(sum, listOf(30, 22)))
        }
    }
}

/** Laporan PDF siap cetak (A4) memakai android.graphics.pdf bawaan. */
object PdfExporter {
    private const val W = 595
    private const val H = 842
    private const val M = 36f

    fun write(context: Context, d: ExportData, out: OutputStream) {
        val doc = PdfDocument()
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
        var c = page.canvas
        val teal = Color.rgb(15, 118, 110)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(15, 23, 42) }
        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; color = Color.rgb(100, 116, 139) }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = Color.rgb(30, 41, 59) }
        val bold = Paint(body).apply { typeface = Typeface.DEFAULT_BOLD }
        val white = Paint(bold).apply { color = Color.WHITE }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)

        // Header
        fill.color = teal
        c.drawRect(0f, 0f, W.toFloat(), 8f, fill)
        c.drawText("WalletMe — Laporan Keuangan", M, 50f, title)
        c.drawText("${d.rangeLabel}  •  ${d.owner.ifBlank { "Pengguna" }}  •  dibuat ${Dates.dateTime(System.currentTimeMillis())}", M, 68f, sub)

        // Kotak ringkasan
        val boxes = listOf(
            Triple("Pemasukan", d.income, Color.rgb(22, 163, 74)),
            Triple("Pengeluaran", d.expense, Color.rgb(220, 38, 38)),
            Triple("Selisih", d.income - d.expense, teal)
        )
        val bw = (W - 2 * M - 20) / 3
        boxes.forEachIndexed { i, (label, v, col) ->
            val x = M + i * (bw + 10)
            fill.color = Color.rgb(241, 245, 249)
            c.drawRoundRect(RectF(x, 84f, x + bw, 134f), 8f, 8f, fill)
            c.drawText(label, x + 10, 102f, sub)
            val p = Paint(bold).apply { textSize = 13f; color = col }
            c.drawText(Money.format(v), x + 10, 124f, p)
        }

        var y = 160f
        // Kategori
        c.drawText("Pengeluaran per kategori", M, y, Paint(bold).apply { textSize = 12f }); y += 14f
        val total = d.expense.coerceAtLeast(1.0)
        for ((k, v) in d.byCategory.take(12)) {
            c.drawText(k.take(32), M, y + 8, body)
            val barX = M + 170; val barW = 220f
            fill.color = Color.rgb(226, 232, 240); c.drawRoundRect(RectF(barX, y, barX + barW, y + 9), 4f, 4f, fill)
            fill.color = teal; c.drawRoundRect(RectF(barX, y, barX + (barW * (v / total)).toFloat().coerceAtLeast(2f), y + 9), 4f, 4f, fill)
            c.drawText(String.format("%.1f%%", v / total * 100), barX + barW + 8, y + 8, body)
            c.drawText(Money.format(v), W - M - body.measureText(Money.format(v)), y + 8, bold)
            y += 15f
        }
        y += 14f

        // Tabel transaksi
        val cols = floatArrayOf(M, M + 62, M + 150, M + 245, W - M)
        fun header() {
            fill.color = teal
            c.drawRect(M - 4, y - 11, W - M + 4, y + 5, fill)
            c.drawText("Tanggal", cols[0], y, white); c.drawText("Kategori", cols[1], y, white)
            c.drawText("Rekening", cols[2], y, white); c.drawText("Catatan", cols[3], y, white)
            val t = "Nominal"; c.drawText(t, cols[4] - white.measureText(t), y, white)
            y += 16f
        }
        header()
        d.rows.sortedByDescending { it.tx.date }.forEachIndexed { i, r ->
            if (y > H - 50) {
                c.drawText("Halaman $pageNo", W / 2f - 20, H - 20f, sub)
                doc.finishPage(page)
                pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
                c = page.canvas
                y = 50f
                header()
            }
            if (i % 2 == 0) { fill.color = Color.rgb(248, 250, 252); c.drawRect(M - 4, y - 10, W - M + 4, y + 4, fill) }
            val cat = when (r.tx.type) {
                TxType.TRANSFER -> "Transfer"
                TxType.DEBT_IN, TxType.DEBT_OUT -> "Hutang/Piutang"
                else -> r.categoryName ?: "-"
            }
            val acc = if (r.tx.type == TxType.TRANSFER) "${r.accountName ?: "?"} → ${r.toAccountName ?: "?"}" else r.accountName ?: "-"
            c.drawText(Dates.short(r.tx.date), cols[0], y, body)
            c.drawText(ellipsize(cat, body, cols[2] - cols[1] - 6), cols[1], y, body)
            c.drawText(ellipsize(acc, body, cols[3] - cols[2] - 6), cols[2], y, body)
            c.drawText(ellipsize(r.tx.note.replace('\n', ' '), body, 150f), cols[3], y, body)
            val v = signedAmount(r)
            val txt = if (r.tx.type == TxType.TRANSFER) Money.format(r.tx.amount) else Money.signed(v, v >= 0)
            val p = Paint(bold).apply {
                color = when (r.tx.type) {
                    TxType.INCOME, TxType.DEBT_IN -> Color.rgb(22, 163, 74)
                    TxType.TRANSFER -> Color.rgb(37, 99, 235)
                    else -> Color.rgb(220, 38, 38)
                }
            }
            c.drawText(txt, cols[4] - p.measureText(txt), y, p)
            y += 14f
        }
        if (d.rows.isEmpty()) c.drawText("Tidak ada transaksi pada periode ini.", M, y + 6, sub)
        c.drawText("Halaman $pageNo  •  WalletMe by Himang_dg  •  s.id/himang", W / 2f - 110, H - 20f, sub)
        doc.finishPage(page)
        doc.writeTo(out)
        doc.close()
    }

    private fun ellipsize(s: String, p: Paint, max: Float): String {
        if (p.measureText(s) <= max) return s
        var t = s
        while (t.isNotEmpty() && p.measureText("$t…") > max) t = t.dropLast(1)
        return "$t…"
    }
}

object ExportFiles {
    fun cacheFile(context: Context, name: String): File = File(File(context.cacheDir, "exports").apply { mkdirs() }, name)
}
