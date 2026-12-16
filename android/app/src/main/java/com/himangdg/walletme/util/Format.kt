package com.himangdg.walletme.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

val ID_LOCALE: Locale = Locale("id", "ID")

object Money {
    private val symbols = DecimalFormatSymbols(ID_LOCALE).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    private val fmt = ThreadLocal.withInitial { DecimalFormat("#,##0.##", symbols) }
    private val fmtInt = ThreadLocal.withInitial { DecimalFormat("#,##0", symbols) }

    private fun r2(v: Double) = round(v * 100.0) / 100.0

    /** Rp 1.250.000 / Rp 1.250,5 (desimal hanya muncul jika ada). */
    fun format(v: Double, withSymbol: Boolean = true): String {
        val x = r2(v)
        val body = fmt.get()!!.format(abs(x))
        val sign = if (x < 0) "-" else ""
        return if (withSymbol) "${sign}Rp $body" else "$sign$body"
    }

    fun signed(v: Double, positive: Boolean): String = (if (positive) "+" else "-") + format(abs(v))

    /** Format ringkas untuk grafik & widget: 1,2 jt / 350 rb. */
    fun compact(v: Double): String {
        val a = abs(v)
        val sign = if (v < 0) "-" else ""
        val s = when {
            a >= 1_000_000_000_000 -> String.format(ID_LOCALE, "%.1f T", a / 1_000_000_000_000)
            a >= 1_000_000_000 -> String.format(ID_LOCALE, "%.1f M", a / 1_000_000_000)
            a >= 1_000_000 -> String.format(ID_LOCALE, "%.1f jt", a / 1_000_000)
            a >= 1_000 -> String.format(ID_LOCALE, "%.0f rb", a / 1_000)
            else -> fmtInt.get()!!.format(a)
        }
        return sign + s.replace(",0 ", " ")
    }

    fun hidden() = "Rp ••••••"
}

/**
 * Input nominal: titik ribuan otomatis, koma untuk desimal (maks 2 angka).
 * Bila keyboard hanya punya tombol titik, titik yang diketik di akhir diubah jadi koma desimal.
 */
object AmountInput {
    private val grouping = DecimalFormat("#,##0", DecimalFormatSymbols(ID_LOCALE).apply { groupingSeparator = '.' })

    fun reformat(old: String, new: String): String {
        var raw = new
        // Titik baru di akhir & belum ada koma -> anggap desimal
        if (new.length == old.length + 1 && new.endsWith(".") && !old.contains(',')) {
            raw = new.dropLast(1) + ","
        }
        val commaIdx = raw.indexOf(',')
        val intPartRaw = if (commaIdx >= 0) raw.substring(0, commaIdx) else raw
        val decRaw = if (commaIdx >= 0) raw.substring(commaIdx + 1) else null
        val intDigits = intPartRaw.filter { it.isDigit() }.trimStart('0').take(15)
        val decDigits = decRaw?.filter { it.isDigit() }?.take(2)
        val intFormatted = when {
            intDigits.isEmpty() && decDigits != null -> "0"
            intDigits.isEmpty() -> ""
            else -> grouping.format(intDigits.toBigInteger())
        }
        return if (decDigits != null) "$intFormatted,$decDigits" else intFormatted
    }

    fun parse(text: String): Double {
        if (text.isBlank()) return 0.0
        return text.replace(".", "").replace(",", ".").toDoubleOrNull() ?: 0.0
    }

    fun fromValue(v: Double): String {
        if (v == 0.0) return ""
        val x = round(abs(v) * 100.0) / 100.0
        val whole = x.toLong()
        val dec = round((x - whole) * 100).toInt()
        val base = grouping.format(whole)
        return if (dec == 0) base else base + "," + dec.toString().padStart(2, '0').trimEnd('0')
    }
}

object Dates {
    private fun f(p: String) = SimpleDateFormat(p, ID_LOCALE)

    fun dayHeader(t: Long): String {
        val today = startOfDay(System.currentTimeMillis())
        val d = startOfDay(t)
        return when (d) {
            today -> "Hari ini, " + f("d MMMM yyyy").format(Date(t))
            today - DAY -> "Kemarin, " + f("d MMMM yyyy").format(Date(t))
            else -> f("EEEE, d MMMM yyyy").format(Date(t))
        }
    }

    fun full(t: Long): String = f("EEEE, d MMM yyyy").format(Date(t))
    fun short(t: Long): String = f("d MMM yyyy").format(Date(t))
    fun shortNoYear(t: Long): String = f("d MMM").format(Date(t))
    fun time(t: Long): String = f("HH:mm").format(Date(t))
    fun dateTime(t: Long): String = f("d MMM yyyy, HH:mm").format(Date(t))
    fun monthYear(t: Long): String = f("MMMM yyyy").format(Date(t))
    fun monthShort(t: Long): String = f("MMM").format(Date(t))
    fun fileStamp(t: Long = System.currentTimeMillis()): String = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(t))
    fun iso(t: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(t))

    const val DAY = 24L * 60 * 60 * 1000

    fun startOfDay(t: Long): Long = Calendar.getInstance().apply {
        timeInMillis = t
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun endOfDay(t: Long): Long = startOfDay(t) + DAY - 1

    /**
     * DatePicker Material mengembalikan tengah malam UTC. Ambil tanggalnya (UTC),
     * lalu gabungkan dengan jam/menit lokal dari [keepTimeOf].
     */
    fun fromPickerUtc(utcMillis: Long, keepTimeOf: Long): Long {
        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        val local = Calendar.getInstance().apply { timeInMillis = keepTimeOf }
        local.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
        return local.timeInMillis
    }

    /** Kebalikan dari [fromPickerUtc]: tanggal lokal -> tengah malam UTC untuk DatePicker. */
    fun toPickerUtc(localMillis: Long): Long {
        val local = Calendar.getInstance().apply { timeInMillis = localMillis }
        return Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        }.timeInMillis
    }

    fun withTime(t: Long, hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        timeInMillis = t; set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun hour(t: Long) = Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.HOUR_OF_DAY)
    fun minute(t: Long) = Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.MINUTE)

    fun daysUntil(t: Long): Int = ((startOfDay(t) - startOfDay(System.currentTimeMillis())) / DAY).toInt()
}

/** Periode pembukuan dengan tanggal awal kustom (misal tiap tanggal 20). */
data class Period(val start: Long, val end: Long, val startDay: Int) {
    val label: String
        get() = if (startDay == 1) Dates.monthYear(start)
        else Dates.shortNoYear(start) + " – " + Dates.short(end)

    val shortLabel: String
        get() = if (startDay == 1) Dates.monthShort(start) else Dates.monthShort(end)

    fun contains(t: Long) = t in start..end
    fun shift(delta: Int): Period {
        val c = Calendar.getInstance().apply { timeInMillis = start; add(Calendar.MONTH, delta) }
        return of(c.timeInMillis, startDay)
    }

    /** Jumlah hari dalam periode & hari yang sudah berjalan. */
    val days: Int get() = (((end + 1) - start) / Dates.DAY).toInt().coerceAtLeast(1)
    fun elapsedDays(now: Long = System.currentTimeMillis()): Int = when {
        now < start -> 0
        now > end -> days
        else -> ((Dates.startOfDay(now) - start) / Dates.DAY).toInt() + 1
    }

    companion object {
        fun of(time: Long, startDay: Int): Period {
            val sd = startDay.coerceIn(1, 28)
            val c = Calendar.getInstance().apply { timeInMillis = time }
            if (c.get(Calendar.DAY_OF_MONTH) < sd) c.add(Calendar.MONTH, -1)
            c.set(Calendar.DAY_OF_MONTH, sd)
            c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
            val start = c.timeInMillis
            c.add(Calendar.MONTH, 1)
            return Period(start, c.timeInMillis - 1, sd)
        }

        fun current(startDay: Int) = of(System.currentTimeMillis(), startDay)
    }
}
