package cl.mideudaaldia.app

import android.app.DatePickerDialog
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.content.Intent
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private val Navy = Color(0xFF14263D)
private val Emerald = Color(0xFF0A9B75)
private val Ink = Color(0xFF172333)
private val Muted = Color(0xFF718096)
private val nf = NumberFormat.getCurrencyInstance(Locale("es", "CL")).apply { maximumFractionDigits = 0 }
private fun money(n: Long) = nf.format(n).replace("\u00a0", " ")

data class Movement(val id: Long, val date: String, val kind: String, val description: String, val amount: Long, val confirmed: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("deuda_local", Context.MODE_PRIVATE) }
    var principal by remember { mutableLongStateOf(prefs.getLong("principal", 1_450_000L)) }
    var monthly by remember { mutableLongStateOf(prefs.getLong("monthly", 100_000L)) }
    var movements by remember { mutableStateOf(loadMovements(prefs)) }
    var tab by remember { mutableStateOf("Inicio") }
    var showAdd by remember { mutableStateOf(false) }
    var month by remember { mutableStateOf(YearMonth.now()) }

    val paid = movements.filter { it.confirmed }.sumOf { it.amount }
    val balance = (principal - paid).coerceAtLeast(0)
    val monthPaid = movements.filter { it.confirmed && it.date.startsWith(month.toString()) }.sumOf { it.amount }
    fun persist(list: List<Movement>) {
        movements = list
        prefs.edit().putString("movements", JSONArray().apply {
            list.forEach { m -> put(JSONObject().apply {
                put("id", m.id); put("date", m.date); put("kind", m.kind)
                put("description", m.description); put("amount", m.amount); put("confirmed", m.confirmed)
            }) }
        }.toString()).apply()
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            val data = JSONObject().apply {
                put("app", "Mi Deuda al Día"); put("principal", principal); put("monthly", monthly)
                put("movements", JSONArray().apply { movements.forEach { m -> put(JSONObject().apply {
                    put("id",m.id); put("date",m.date); put("kind",m.kind); put("description",m.description)
                    put("amount",m.amount); put("confirmed",m.confirmed)
                }) } })
            }.toString(2)
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(data.toByteArray()) }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) try {
            val json = ctx.contentResolver.openInputStream(uri)!!.bufferedReader().readText()
            val obj = JSONObject(json)
            principal = obj.optLong("principal", 1_450_000L); monthly = obj.optLong("monthly", 100_000L)
            prefs.edit().putLong("principal", principal).putLong("monthly", monthly).apply()
            val arr = obj.getJSONArray("movements")
            val restored = (0 until arr.length()).map { i -> arr.getJSONObject(i).let {
                Movement(it.getLong("id"),it.getString("date"),it.getString("kind"),it.getString("description"),it.getLong("amount"),it.getBoolean("confirmed"))
            } }
            persist(restored)
        } catch (_: Exception) { }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Emerald, background = Color(0xFFF4F7FA))) {
        Scaffold(
            containerColor = Color(0xFFF4F7FA),
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    listOf("Inicio", "Calendario", "Movimientos", "Respaldo").forEach { item ->
                        NavigationBarItem(selected = tab == item, onClick = { tab = item },
                            icon = { Icon(when(item) { "Inicio" -> Icons.Default.Home; "Calendario" -> Icons.Default.CalendarMonth; "Movimientos" -> Icons.Default.ReceiptLong; else -> Icons.Default.CloudDone }, null) },
                            label = { Text(item, fontSize = 10.sp) })
                    }
                }
            },
            floatingActionButton = {
                if (tab != "Respaldo") FloatingActionButton(onClick = { showAdd = true }, containerColor = Emerald, contentColor = Color.White) {
                    Icon(Icons.Default.Add, "Registrar movimiento")
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(14.dp))
                Text("MI DEUDA AL DÍA", color = Navy, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text("Control claro de cada peso abonado", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                when(tab) {
                    "Inicio" -> {
                        Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp)) {
                                Text("SALDO PENDIENTE", color = Color(0xFFB9C8D8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(money(balance), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(14.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Metric("Préstamo inicial", money(principal), Color.White)
                                    Metric("Total abonado", money(paid), Color(0xFF68E0B5))
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(16.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Meta de este mes", fontWeight = FontWeight.Bold, color = Ink)
                                    Text(money(monthly), color = Navy, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(progress = { (monthPaid.toFloat() / monthly.coerceAtLeast(1)).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), color = Emerald, trackColor = Color(0xFFE7EDF1))
                                Spacer(Modifier.height(6.dp))
                                Text("${money(monthPaid)} abonados · ${((monthPaid.toDouble()/monthly.coerceAtLeast(1))*100).toInt()}% de la meta", color = Muted, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Movimientos recientes", fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.height(6.dp))
                        LazyColumn { items(movements.sortedByDescending { it.date }.take(8)) { MovementRow(it) } }
                    }
                    "Calendario" -> CalendarScreen(month, { month = it }, movements)
                    "Movimientos" -> LazyColumn { items(movements.sortedByDescending { it.date }) { m ->
                        MovementRow(m, onConfirm = { persist(movements.map { if(it.id==m.id) it.copy(confirmed=!it.confirmed) else it }) },
                            onDelete = { persist(movements.filterNot { it.id==m.id }) })
                    } }
                    else -> {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Respaldo y recuperación", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text("Guarda una copia JSON en Google Drive usando el selector de archivos de Android. También puedes restaurarla después.", color = Muted, fontSize = 13.sp)
                                Button(onClick = { backupLauncher.launch("Mi_Deuda_al_Dia_respaldo.json") }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.CloudUpload, null); Spacer(Modifier.width(8.dp)); Text("Guardar respaldo en Drive")
                                }
                                OutlinedButton(onClick = { restoreLauncher.launch("application/json") }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.Restore, null); Spacer(Modifier.width(8.dp)); Text("Restaurar respaldo")
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { createPdf(ctx, principal, monthly, movements) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Emerald)) {
                            Icon(Icons.Default.PictureAsPdf, null); Spacer(Modifier.width(8.dp)); Text("Generar y compartir informe PDF")
                        }
                        Text("Elige WhatsApp en el menú de compartir de Android.", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
    if (showAdd) AddMovementDialog(onDismiss = { showAdd = false }, onSave = { date, kind, desc, amount, confirmed ->
        persist(movements + Movement(System.currentTimeMillis(), date, kind, desc, amount, confirmed))
        showAdd = false
    })
}

@Composable private fun Metric(label: String, value: String, color: Color) {
    Column { Text(label, color = Color(0xFFB9C8D8), fontSize = 10.sp); Text(value, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

@Composable private fun MovementRow(m: Movement, onConfirm: (() -> Unit)? = null, onDelete: (() -> Unit)? = null) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(when(m.kind) { "Trabajo extra" -> Icons.Default.Handyman; "Cuota mensual" -> Icons.Default.CalendarMonth; else -> Icons.Default.Payments }, null, tint = Emerald)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(m.description.ifBlank { m.kind }, fontWeight = FontWeight.SemiBold, color = Ink)
                Text("${m.date} · ${m.kind} · ${if(m.confirmed) "Confirmado" else "Pendiente"}", color = Muted, fontSize = 10.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(money(m.amount), fontWeight = FontWeight.Bold, color = if(m.confirmed) Emerald else Ink)
                if (onConfirm != null) Row {
                    Text(if(m.confirmed) "Revertir" else "Confirmar", color = Navy, fontSize = 10.sp, modifier = Modifier.clickable { onConfirm() })
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Default.DeleteOutline, null, tint = Color(0xFFB54A4A), modifier = Modifier.size(16.dp).clickable { onDelete?.invoke() })
                }
            }
        }
    }
}

@Composable private fun CalendarScreen(month: YearMonth, change: (YearMonth)->Unit, movements: List<Movement>) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = { change(month.minusMonths(1)) }) { Icon(Icons.Default.ChevronLeft, null) }
            Text(month.month.name.lowercase().replaceFirstChar { it.uppercase() } + " " + month.year, fontWeight = FontWeight.Bold, color = Navy)
            IconButton(onClick = { change(month.plusMonths(1)) }) { Icon(Icons.Default.ChevronRight, null) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf("L","M","X","J","V","S","D").forEach { Text(it, modifier = Modifier.weight(1f), color = Muted, fontWeight = FontWeight.Bold) }
        }
        val first = month.atDay(1).dayOfWeek.value - 1
        val days = month.lengthOfMonth()
        val cells = List(first) { 0 } + (1..days).toList()
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (week + List(7-week.size) { 0 }).forEach { day ->
                    val dayStr = if(day>0) month.atDay(day).toString() else ""
                    val total = movements.filter { it.date == dayStr && it.confirmed }.sumOf { it.amount }
                    Box(Modifier.weight(1f).padding(2.dp).height(48.dp).background(if(total>0) Color(0xFFDDF5EC) else Color.White, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if(day==0) "" else "$day", color = Ink, fontSize = 12.sp)
                            if(total>0) Box(Modifier.size(5.dp).background(Emerald, RoundedCornerShape(50)))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Los días en verde tienen abonos confirmados.", color = Muted, fontSize = 12.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun AddMovementDialog(onDismiss: ()->Unit, onSave: (String,String,String,Long,Boolean)->Unit) {
    val ctx = LocalContext.current
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var kind by remember { mutableStateOf("Abono diario") }
    var description by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(true) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Nuevo movimiento") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val d=LocalDate.parse(date)
                DatePickerDialog(ctx, { _, y, m, day -> date=LocalDate.of(y,m+1,day).toString() }, d.year,d.monthValue-1,d.dayOfMonth).show()
            }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.CalendarToday,null); Spacer(Modifier.width(8.dp)); Text(date) }
            var expanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=!expanded}) {
                OutlinedTextField(value=kind,onValueChange={},readOnly=true,label={Text("Tipo")},modifier=Modifier.menuAnchor().fillMaxWidth(),trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(expanded)})
                ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                    listOf("Abono diario","Cuota mensual","Trabajo extra").forEach { DropdownMenuItem(text={Text(it)},onClick={kind=it;expanded=false}) }
                }
            }
            OutlinedTextField(value=description,onValueChange={description=it},label={Text("Descripción (opcional)")},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(value=amount,onValueChange={amount=it.filter(Char::isDigit)},label={Text("Monto en CLP")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
            Row(verticalAlignment=Alignment.CenterVertically) {
                Checkbox(checked=confirmed,onCheckedChange={confirmed=it})
                Text("Confirmado y abonado a la deuda", fontSize=12.sp)
            }
        }
    }, confirmButton = { Button(enabled=(amount.toLongOrNull()?:0)>0,onClick={onSave(date,kind,description,amount.toLong(),confirmed)}) { Text("Guardar") } }, dismissButton = { TextButton(onClick=onDismiss){Text("Cancelar")} })
}

private fun loadMovements(prefs: android.content.SharedPreferences): List<Movement> = try {
    val arr = JSONArray(prefs.getString("movements","[]"))
    (0 until arr.length()).map { i -> arr.getJSONObject(i).let { Movement(it.getLong("id"),it.getString("date"),it.getString("kind"),it.getString("description"),it.getLong("amount"),it.getBoolean("confirmed")) } }
} catch (_: Exception) { emptyList() }

private fun createPdf(ctx: Context, principal: Long, monthly: Long, movements: List<Movement>) {
    val pdf = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595,842,1).create()
    val page = pdf.startPage(pageInfo)
    val c = page.canvas
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = android.graphics.Color.rgb(20,38,61); paint.textSize=22f; paint.isFakeBoldText=true
    c.drawText("MI DEUDA AL DÍA", 40f, 55f, paint)
    paint.textSize=10f; paint.isFakeBoldText=false; paint.color=android.graphics.Color.DKGRAY
    c.drawText("ESTADO DE CUENTA Y REGISTRO DE ABONOS",40f,78f,paint)
    val paid=movements.filter{it.confirmed}.sumOf{it.amount}
    val balance=(principal-paid).coerceAtLeast(0)
    paint.textSize=12f
    c.drawText("Préstamo inicial: ${money(principal)}",40f,120f,paint)
    c.drawText("Cuota mensual acordada: ${money(monthly)}",40f,143f,paint)
    c.drawText("Total abonado confirmado: ${money(paid)}",40f,166f,paint)
    paint.color=android.graphics.Color.rgb(10,155,117); paint.isFakeBoldText=true
    c.drawText("Saldo pendiente: ${money(balance)}",40f,195f,paint)
    paint.color=android.graphics.Color.DKGRAY; paint.isFakeBoldText=false; paint.textSize=9f
    var y=235f
    c.drawText("FECHA",40f,y,paint); c.drawText("TIPO / DESCRIPCIÓN",125f,y,paint); c.drawText("MONTO",475f,y,paint)
    y+=10f; c.drawLine(40f,y,555f,y,paint); y+=20f
    movements.sortedBy { it.date }.forEach { m ->
        if(y>790f) return@forEach
        c.drawText(m.date,40f,y,paint)
        c.drawText((m.kind+" - "+m.description).take(48),125f,y,paint)
        c.drawText(money(m.amount),475f,y,paint)
        y+=19f
    }
    paint.textSize=8f
    c.drawText("Los movimientos pendientes no se incluyen en el saldo abonado.",40f,815f,paint)
    pdf.finishPage(page)
    val file=java.io.File(ctx.cacheDir,"estado_cuenta_mi_deuda.pdf")
    file.outputStream().use { pdf.writeTo(it) }; pdf.close()
    val uri=androidx.core.content.FileProvider.getUriForFile(ctx,"${ctx.packageName}.provider",file)
    val intent=Intent(Intent.ACTION_SEND).apply { type="application/pdf"; putExtra(Intent.EXTRA_STREAM,uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); putExtra(Intent.EXTRA_SUBJECT,"Estado de cuenta - Mi Deuda al Día"); putExtra(Intent.EXTRA_TEXT,"Te comparto el estado de cuenta actualizado de los pagos y abonos.") }
    ctx.startActivity(Intent.createChooser(intent,"Compartir informe PDF"))
}
