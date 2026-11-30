@file:OptIn(ExperimentalMaterial3Api::class)
package com.finanstakip.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

val Navy = Color(0xFF0A1A2F); val NavyL = Color(0xFF12294A)
val Teal = Color(0xFF1ED6C0); val Green = Color(0xFF2ECC71); val Red = Color(0xFFE5484D)
fun typeColor(t: String) = when (t) { Type.INCOME -> Green; Type.EXPENSE -> Red; else -> Teal }

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    val cs = if (dark) darkColorScheme(primary = Teal, onPrimary = Navy, background = Navy, surface = NavyL,
        onBackground = Color(0xFFEAF2FF), onSurface = Color(0xFFEAF2FF), surfaceVariant = NavyL,
        onSurfaceVariant = Color(0xFFA9BBD6), secondaryContainer = Color(0xFF1B3A63), onSecondaryContainer = Color.White)
    else lightColorScheme(primary = Color(0xFF0B7F73), onPrimary = Color.White, background = Color(0xFFF4F8FC),
        surface = Color.White, onBackground = Navy, onSurface = Navy)
    MaterialTheme(colorScheme = cs, content = content)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        setContent {
            var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
            AppTheme(dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    App(dark) { dark = it; prefs.edit().putBoolean("dark", it).apply() }
                }
            }
        }
    }
}

@Composable
fun App(dark: Boolean, setDark: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val dao = remember { AppDb.get(ctx).dao() }
    val entries by dao.observeAll().collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf("home") }
    BackHandler(screen != "home") { screen = "home" }
    val back = { screen = "home" }
    when (screen) {
        "home" -> Home { screen = it }
        Type.INCOME, Type.EXPENSE, Type.SAVING -> Records(entries, dao, scope, screen, false, back)
        "history" -> Records(entries, dao, scope, Type.INCOME, true, back)
        "analysis" -> Analysis(entries, back)
        "export" -> ExportScreen(entries, back)
        else -> SettingsScreen(entries, dao, scope, dark, setDark, back)
    }
}

@Composable
fun Page(title: String, onBack: (() -> Unit)?, fab: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(title) },
                navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
        },
        floatingActionButton = fab, containerColor = MaterialTheme.colorScheme.background
    ) { pad -> Column(Modifier.padding(pad).padding(horizontal = 16.dp), content = content) }
}

private data class Item(val title: String, val icon: ImageVector, val route: String, val color: Color)

@Composable
fun Home(go: (String) -> Unit) {
    val items = listOf(
        Item("Gelir Ekle", Icons.Default.Add, Type.INCOME, Green),
        Item("Gider Ekle", Icons.Default.Add, Type.EXPENSE, Red),
        Item("Birikim Ekle", Icons.Default.Add, Type.SAVING, Teal),
        Item("Geçmiş Kayıtlar", Icons.AutoMirrored.Filled.List, "history", Color(0xFF8FA8C8)),
        Item("Dönemsel Analiz", Icons.Default.Search, "analysis", Color(0xFF8FA8C8)),
        Item("Veri Dışa Aktarma", Icons.Default.Share, "export", Color(0xFF8FA8C8)),
        Item("Ayarlar", Icons.Default.Settings, "settings", Color(0xFF8FA8C8)))
    Page("Finans Takip", null) {
        LazyColumn {
            items(items) { it ->
                Card(onClick = { go(it.route) }, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(it.icon, null, tint = it.color); Spacer(Modifier.width(16.dp))
                        Text(it.title, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun YearStepper(year: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
        TextButton({ onChange(year - 1) }) { Text("‹", fontSize = 26.sp) }
        Text("$year", style = MaterialTheme.typography.titleLarge)
        TextButton({ onChange(year + 1) }) { Text("›", fontSize = 26.sp) }
    }
}

@Composable
fun MonthChips(month: Int, allowAll: Boolean, onSelect: (Int) -> Unit) {
    val opts = (if (allowAll) listOf(0) else emptyList()) + (1..12)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(opts) { m ->
            FilterChip(selected = m == month, onClick = { onSelect(m) },
                label = { Text(if (m == 0) "Tümü" else MONTHS[m - 1].take(3)) })
        }
    }
}

@Composable
fun DateField(label: String, date: LocalDate, onChange: (LocalDate) -> Unit) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { show = true }, modifier = Modifier.fillMaxWidth()) { Text("$label: ${date.format(DF)}") }
    if (show) {
        val st = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { show = false },
            confirmButton = { TextButton({
                st.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                show = false }) { Text("Tamam") } },
            dismissButton = { TextButton({ show = false }) { Text("İptal") } }) { DatePicker(st) }
    }
}

@Composable
fun CategoryPicker(label: String, value: String, options: List<String>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("$label: $value") }
        DropdownMenu(open, { open = false }) {
            options.forEach { o -> DropdownMenuItem(text = { Text(o) }, onClick = { onSelect(o); open = false }) }
        }
    }
}

@Composable
fun Records(all: List<Entry>, dao: EntryDao, scope: CoroutineScope, startType: String, history: Boolean, onBack: () -> Unit) {
    val now = LocalDate.now()
    var type by remember { mutableStateOf(startType) }
    var year by remember { mutableIntStateOf(now.year) }
    var month by remember { mutableIntStateOf(now.monthValue) }   // 0 = tüm yıl
    var newest by remember { mutableStateOf(true) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var deleting by remember { mutableStateOf<Entry?>(null) }
    val list = all.filter { it.type == type && it.year == year && (month == 0 || it.month == month) }
        .sortedBy { it.dateEpochDay }.let { if (newest) it.reversed() else it }

    Page(if (history) "Geçmiş Kayıtlar" else "${typeLabel(type)} Kayıtları", onBack,
        fab = { FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Default.Add, "Ekle") } }) {
        if (history) TabRow(selectedTabIndex = Type.all.indexOf(type)) {
            Type.all.forEach { t -> Tab(selected = t == type, onClick = { type = t }, text = { Text(typeLabel(t)) }) }
        }
        YearStepper(year) { year = it }
        MonthChips(month, true) { month = it }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("${list.size} kayıt", style = MaterialTheme.typography.bodySmall)
            TextButton({ newest = !newest }) { Text(if (newest) "Yeni → Eski" else "Eski → Yeni") }
        }
        if (list.isEmpty()) Text("Bu dönemde kayıt yok.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(Modifier.weight(1f)) {
            items(list, key = { it.id }) { e ->
                Card(onClick = { editing = e }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.description, fontWeight = FontWeight.Medium)
                            Text("${e.category} • ${e.date().format(DF)}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(money(e.amountMinor), color = typeColor(e.type), fontWeight = FontWeight.Bold)
                        IconButton({ deleting = e }) { Icon(Icons.Default.Delete, "Sil") }
                    }
                }
            }
        }
    }
    if (adding) EntryDialog(type, null, { adding = false }) { e -> scope.launch { dao.insert(e) }; adding = false }
    editing?.let { cur -> EntryDialog(cur.type, cur, { editing = null }) { e -> scope.launch { dao.update(e) }; editing = null } }
    deleting?.let { d ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Kaydı sil") },
            text = { Text("\"${d.description}\" (${money(d.amountMinor)}) silinecek. Emin misiniz?") },
            confirmButton = { TextButton({ scope.launch { dao.delete(d) }; deleting = null }) { Text("Sil", color = Red) } },
            dismissButton = { TextButton({ deleting = null }) { Text("Vazgeç") } })
    }
}

@Composable
fun EntryDialog(type: String, initial: Entry?, onDismiss: () -> Unit, onSave: (Entry) -> Unit) {
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var cat by remember { mutableStateOf(initial?.category ?: categories(type).first()) }
    var amount by remember { mutableStateOf(initial?.let { BigDecimal.valueOf(it.amountMinor, 2).toPlainString().replace('.', ',') } ?: "") }
    var date by remember { mutableStateOf(initial?.date() ?: LocalDate.now()) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text((if (initial == null) "Yeni " else "Düzenle: ") + typeLabel(type)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(desc, { desc = it }, label = { Text("Açıklama") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                CategoryPicker(if (type == Type.SAVING) "Tür" else "Kategori", cat, categories(type)) { cat = it }
                OutlinedTextField(amount, { amount = it; error = false }, label = { Text("Tutar (₺)") }, singleLine = true,
                    isError = error, supportingText = { if (error) Text("Geçerli bir tutar girin") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                DateField("Tarih", date) { date = it }
                Text("Dönem: ${MONTHS[date.monthValue - 1]} ${date.year}", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton({
            val m = parseMinor(amount)
            if (m == null) error = true
            else onSave(Entry(initial?.id ?: 0, type, desc.trim().ifEmpty { cat }, cat, m, date.toEpochDay(), date.year, date.monthValue))
        }) { Text("Kaydet") } },
        dismissButton = { TextButton(onDismiss) { Text("İptal") } })
}

private data class Res(val inc: Long, val exp: Long, val sav: Long)

@Composable
fun Line(label: String, v: Long, color: Color = Color.Unspecified, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), Arrangement.SpaceBetween) {
        Text(label)
        Text(money(v), color = color, fontWeight = if (bold) FontWeight.Bold else null)
    }
}

@Composable
fun Analysis(all: List<Entry>, onBack: () -> Unit) {
    val now = LocalDate.now()
    var tab by remember { mutableIntStateOf(0) }
    var year by remember { mutableIntStateOf(now.year) }
    var sel by remember { mutableStateOf(setOf<Int>()) }          // yıl*100+ay
    var from by remember { mutableStateOf(now.withDayOfMonth(1)) }
    var to by remember { mutableStateOf(now) }
    var res by remember { mutableStateOf<Res?>(null) }
    Page("Dönemsel Analiz", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0; res = null }, text = { Text("Aylar") })
                Tab(tab == 1, { tab = 1; res = null }, text = { Text("Tarih aralığı") })
            }
            Spacer(Modifier.height(8.dp))
            if (tab == 0) {
                YearStepper(year) { year = it }
                (1..12).chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { m ->
                            val k = year * 100 + m
                            FilterChip(k in sel, { sel = if (k in sel) sel - k else sel + k; res = null },
                                label = { Text(MONTHS[m - 1].take(3)) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton({ sel = sel + (1..12).map { year * 100 + it }; res = null }) { Text("$year yılının tamamı") }
                    TextButton({ sel = emptySet(); res = null }) { Text("Temizle") }
                }
                Text(if (sel.isEmpty()) "Hiç ay seçilmedi." else "Seçilen: " + sel.sorted().joinToString(", ") { "${MONTHS[it % 100 - 1]} ${it / 100}" },
                    style = MaterialTheme.typography.bodySmall)
            } else {
                DateField("Başlangıç", from) { from = it; res = null }
                Spacer(Modifier.height(6.dp))
                DateField("Bitiş", to) { to = it; res = null }
            }
            Spacer(Modifier.height(12.dp))
            val ctx = LocalContext.current
            Button(modifier = Modifier.fillMaxWidth(), onClick = {
                val f = if (tab == 0) all.filter { (it.year * 100 + it.month) in sel }
                        else all.filter { it.dateEpochDay in from.toEpochDay()..to.toEpochDay() }
                if (tab == 0 && sel.isEmpty() || tab == 1 && from.isAfter(to))
                    Toast.makeText(ctx, "Dönem seçimini kontrol edin", Toast.LENGTH_SHORT).show()
                else res = Res(f.filter { it.type == Type.INCOME }.sumOf { it.amountMinor },
                    f.filter { it.type == Type.EXPENSE }.sumOf { it.amountMinor },
                    f.filter { it.type == Type.SAVING }.sumOf { it.amountMinor })
            }) { Text("Hesapla") }
            res?.let { r ->
                Spacer(Modifier.height(12.dp))
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Line("Toplam gelir", r.inc, Green); Line("Toplam gider", r.exp, Red); Line("Toplam birikim", r.sav, Teal)
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Line("Gelir − Gider", r.inc - r.exp, bold = true)
                        Line("Gelir − Gider − Birikim", r.inc - r.exp - r.sav, bold = true)
                        Text("Birikim, gider olarak ayrıca sayılmaz; yalnızca son satırda nakitten ayrılan tutar olarak düşülür.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick); Text(label)
    }
}

@Composable
fun ExportScreen(all: List<Entry>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val now = LocalDate.now()
    var fmt by remember { mutableIntStateOf(0) }
    var sc by remember { mutableIntStateOf(0) }
    var year by remember { mutableIntStateOf(now.year) }
    var month by remember { mutableIntStateOf(now.monthValue) }
    var from by remember { mutableStateOf(now.withDayOfMonth(1)) }
    var to by remember { mutableStateOf(now) }
    Page("Veri Dışa Aktarma", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Biçim", style = MaterialTheme.typography.titleSmall)
            Choice("CSV", fmt == 0) { fmt = 0 }
            Choice("Excel ile açılabilir (.csv, ; ayraçlı)", fmt == 1) { fmt = 1 }
            Choice("JSON yedekleme", fmt == 2) { fmt = 2 }
            Spacer(Modifier.height(8.dp))
            Text("Kapsam", style = MaterialTheme.typography.titleSmall)
            Choice("Tüm veriler", sc == 0) { sc = 0 }
            Choice("Seçilen yıl", sc == 1) { sc = 1 }
            Choice("Seçilen ay", sc == 2) { sc = 2 }
            Choice("Tarih aralığı", sc == 3) { sc = 3 }
            if (sc == 1 || sc == 2) YearStepper(year) { year = it }
            if (sc == 2) MonthChips(month, false) { month = it }
            if (sc == 3) { DateField("Başlangıç", from) { from = it }; Spacer(Modifier.height(6.dp)); DateField("Bitiş", to) { to = it } }
            Spacer(Modifier.height(16.dp))
            Button(modifier = Modifier.fillMaxWidth(), onClick = {
                val list = when (sc) {
                    0 -> all
                    1 -> all.filter { it.year == year }
                    2 -> all.filter { it.year == year && it.month == month }
                    else -> all.filter { it.dateEpochDay in from.toEpochDay()..to.toEpochDay() }
                }
                if (list.isEmpty()) Toast.makeText(ctx, "Dışa aktarılacak kayıt yok", Toast.LENGTH_SHORT).show()
                else {
                    val (text, ext, mime) = when (fmt) {
                        0 -> Triple(Exporter.csv(list, false), "csv", "text/csv")
                        1 -> Triple(Exporter.csv(list, true), "csv", "text/csv")
                        else -> Triple(Exporter.json(list), "json", "application/json")
                    }
                    Exporter.share(ctx, "finans_${LocalDate.now()}${if (fmt == 1) "_excel" else ""}.$ext", text, mime)
                }
            }) { Text("Dışa Aktar") }
        }
    }
}

@Composable
fun SettingsScreen(all: List<Entry>, dao: EntryDao, scope: CoroutineScope, dark: Boolean, setDark: (Boolean) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<List<Entry>?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            val t = ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
            pending = Exporter.parse(t)
        } catch (e: Exception) { Toast.makeText(ctx, "Yedek dosyası okunamadı veya geçersiz", Toast.LENGTH_LONG).show() }
    }
    Page("Ayarlar", onBack) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Koyu tema"); Switch(dark, setDark)
        }
        Spacer(Modifier.height(16.dp))
        Text("Yedekleme ve geri yükleme", style = MaterialTheme.typography.titleSmall)
        Text("Yedek, tüm kayıtları içeren bir JSON dosyasıdır. Dosyayı Samsung Dosyalarım, Drive vb. ile saklayabilirsiniz.",
            style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        Button(modifier = Modifier.fillMaxWidth(), onClick = {
            if (all.isEmpty()) Toast.makeText(ctx, "Yedeklenecek kayıt yok", Toast.LENGTH_SHORT).show()
            else Exporter.share(ctx, "finans_yedek_${LocalDate.now()}.json", Exporter.json(all), "application/json")
        }) { Text("Yedek Al (JSON)") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { picker.launch(arrayOf("*/*")) }) { Text("Yedekten Geri Yükle") }
        Spacer(Modifier.height(16.dp))
        Text("Veriler yalnızca bu telefonda saklanır. Uygulama internet veya depolama izni istemez.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    pending?.let { p ->
        AlertDialog(onDismissRequest = { pending = null }, title = { Text("Geri yükle") },
            text = { Text("Mevcut ${all.size} kayıt silinecek ve yedekteki ${p.size} kayıt yüklenecek. Devam edilsin mi?") },
            confirmButton = { TextButton({ scope.launch { dao.replaceAll(p) }; pending = null }) { Text("Evet, değiştir", color = Red) } },
            dismissButton = { TextButton({ pending = null }) { Text("Vazgeç") } })
    }
}
