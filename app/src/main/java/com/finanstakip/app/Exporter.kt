package com.finanstakip.app

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

object Exporter {
    /** excel=true: UTF-8 BOM + ';' ayraç + ondalık virgül (Türkçe Excel'de doğrudan açılır). */
    fun csv(list: List<Entry>, excel: Boolean): String {
        val sep = if (excel) ";" else ","
        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        val sb = StringBuilder()
        if (excel) sb.append('\uFEFF')
        sb.append(listOf("Tür", "Açıklama", "Kategori", "Tutar (TL)", "Tarih", "Ay", "Yıl").joinToString(sep)).append("\r\n")
        for (e in list.sortedBy { it.dateEpochDay }) {
            val amt = BigDecimal.valueOf(e.amountMinor, 2).toPlainString().let { if (excel) it.replace('.', ',') else it }
            sb.append(listOf(typeLabel(e.type), q(e.description), q(e.category), amt, e.date().format(DF), e.month, e.year)
                .joinToString(sep)).append("\r\n")
        }
        return sb.toString()
    }

    fun json(list: List<Entry>): String {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("type", it.type).put("description", it.description).put("category", it.category)
                .put("amountMinor", it.amountMinor).put("dateEpochDay", it.dateEpochDay))
        }
        return JSONObject().put("app", "FinansTakip").put("version", 1).put("entries", arr).toString(2)
    }

    /** Geçersiz dosyada istisna fırlatır; çağıran yakalamalıdır. */
    fun parse(text: String): List<Entry> {
        val a = JSONObject(text).getJSONArray("entries")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            val type = o.getString("type"); require(type in Type.all)
            val minor = o.getLong("amountMinor"); require(minor > 0)
            val d = LocalDate.ofEpochDay(o.getLong("dateEpochDay"))
            Entry(0, type, o.getString("description"), o.getString("category"), minor, d.toEpochDay(), d.year, d.monthValue)
        }
    }

    fun share(ctx: Context, name: String, text: String, mime: String) {
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, name).apply { writeText(text, Charsets.UTF_8) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Dosyayı kaydet / paylaş"))
    }
}
