@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.omidvpn.app

import android.os.Bundle
import android.net.VpnService
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
import java.net.URL
import java.util.Base64

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OmidVpnApp() }
    }
}

private val Navy = Color(0xFF061A33)
private val Panel = Color(0xFF102B49)
private val Mint = Color(0xFF2697FF)
private val Muted = Color(0xFF9BB6D2)

private data class VpnNode(
    val id: String,
    val config: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val ping: Long? = null,
    val supported: Boolean = protocol in setOf("VLESS", "VMess", "Trojan", "Shadowsocks")
)

private val feedUrls = listOf(
    "https://raw.githubusercontent.com/mahdibland/V2RayAggregator/master/sub/sub_merge.txt",
    "https://raw.githubusercontent.com/peasoft/NoMoreWalls/master/list.txt",
    "https://raw.githubusercontent.com/aiboboxx/v2rayfree/main/v2"
)

private fun decodeSubscription(input: String): String {
    val clean = input.trim()
    if (clean.isEmpty()) return clean
    return try {
        val decoded = Base64.getMimeDecoder().decode(clean)
        String(decoded, Charsets.UTF_8).takeIf { it.contains("://") } ?: clean
    } catch (_: Exception) { clean }
}

private fun parseNodes(raw: String): List<VpnNode> {
    val decoded = decodeSubscription(raw)
    val out = mutableListOf<VpnNode>()
    // OpenVPN text profiles: collect "remote host port" directives.
    Regex("""(?im)^\s*remote\s+([^\s]+)(?:\s+(\d+))?""").findAll(decoded).forEach { match ->
        val host = match.groupValues[1]
        val port = match.groupValues[2].toIntOrNull() ?: 1194
        out.add(VpnNode("OpenVPN_${host}_$port", decoded, "OpenVPN", host, port))
    }
    for (line in decoded.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }) {
        val scheme = line.substringBefore("://", "").lowercase()
        if (scheme == "vmess") {
            try {
                val payload = line.substringAfter("://").substringBefore("#")
                val json = String(Base64.getMimeDecoder().decode(payload), Charsets.UTF_8)
                val host = Regex("\\\"add\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").find(json)?.groupValues?.get(1)
                val port = Regex("\\\"port\\\"\\s*:\\s*\\\"?(\\d+)").find(json)?.groupValues?.get(1)?.toIntOrNull() ?: 443
                if (!host.isNullOrBlank()) out.add(VpnNode("VMess_${host}_$port", line, "VMess", host, port))
            } catch (_: Exception) { }
            continue
        }
        val protocol = when (scheme) {
            "vless" -> "VLESS"
            "trojan" -> "Trojan"
            "ss", "shadowsocks" -> "Shadowsocks"
            "wireguard" -> "WireGuard"
            "openvpn", "ovpn" -> "OpenVPN"
            else -> continue
        }
        try {
            val uri = URI(line)
            val host = uri.host ?: continue
            val port = if (uri.port in 1..65535) uri.port else when (protocol) {
                "OpenVPN" -> 1194
                "WireGuard" -> 51820
                else -> 443
            }
            out.add(VpnNode("${protocol}_${host}_$port", line, protocol, host, port))
        } catch (_: Exception) { }
    }
    return out.distinctBy { it.id }
}

private suspend fun fetchNodes(): Pair<List<VpnNode>, List<String>> = withContext(Dispatchers.IO) {
    val all = mutableListOf<VpnNode>()
    val errors = mutableListOf<String>()
    feedUrls.forEachIndexed { index, url ->
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.setRequestProperty("User-Agent", "OmidVPN-Android")
            connection.connect()
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()
            val parsed = parseNodes(body)
            if (parsed.isEmpty()) errors.add("منبع ${index + 1}: کانفیگ قابل‌شناسایی نداشت")
            all.addAll(parsed.take((20 - all.size).coerceAtLeast(0)))
        } catch (e: Exception) {
            errors.add("منبع ${index + 1}: دریافت ناموفق")
        }
    }
    Pair(all.distinctBy { it.id }, errors)
}

private suspend fun measurePing(node: VpnNode): VpnNode = withContext(Dispatchers.IO) {
    val start = System.nanoTime()
    try {
        Socket().use { socket -> socket.connect(java.net.InetSocketAddress(node.host, node.port), 3500) }
        node.copy(ping = (System.nanoTime() - start) / 1_000_000)
    } catch (_: Exception) { node.copy(ping = null) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OmidVpnApp() {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var vpnPermissionGranted by remember { mutableStateOf(VpnService.prepare(context) == null) }
    var engineRunning by remember { mutableStateOf(false) }
    var engineActive by remember { mutableStateOf(false) }
    var engineMessage by remember { mutableStateOf("VPN engine disconnected") }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: Intent?) {
                if (intent?.action == OmidVpnService.ACTION_STATUS) {
                    engineRunning = intent.getBooleanExtra(OmidVpnService.EXTRA_CONNECTED, false)
                    engineActive = intent.getBooleanExtra(OmidVpnService.EXTRA_ENGINE_ACTIVE, false)
                    engineMessage = intent.getStringExtra(OmidVpnService.EXTRA_MESSAGE) ?: ""
                }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(OmidVpnService.ACTION_STATUS), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    val vpnPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vpnPermissionGranted = VpnService.prepare(context) == null
    }
    var nodes by remember { mutableStateOf(emptyList<VpnNode>()) }
    var filter by remember { mutableStateOf("همه") }
    var location by remember { mutableStateOf("همه کشورها") }
    var loading by remember { mutableStateOf(false) }
    var measuring by remember { mutableStateOf(false) }
    var sortByPing by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var locationOpen by remember { mutableStateOf(false) }
    var feedWarningOpen by remember { mutableStateOf(false) }
    var manualConfigOpen by remember { mutableStateOf(false) }
    var manualConfigText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("برای دریافت سرورها، دکمه بروزرسانی را بزنید") }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }
    val selectedNode = nodes.firstOrNull { it.id == selectedNodeId }
    var sourceErrors by remember { mutableStateOf(emptyList<String>()) }

    val types = listOf("همه", "VLESS", "VMess", "Trojan", "Shadowsocks", "OpenVPN", "WireGuard")
    val visibleNodes = nodes.filter { filter == "همه" || it.protocol == filter || (filter == "V2Ray" && (it.protocol == "VLESS" || it.protocol == "VMess")) }
        .let { list -> if (sortByPing) list.sortedBy { it.ping ?: Long.MAX_VALUE } else list }

    MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Navy, surface = Panel)) {
        Scaffold(containerColor = Navy, topBar = {
            TopAppBar(
                title = { Column { Text("OMID VPN", fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp); Text("سرورها و وضعیت اتصال", color = Muted, fontSize = 11.sp) } },
                actions = {
                    IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Default.Settings, "تنظیمات", tint = Mint) }
                    IconButton(onClick = { if (!loading) feedWarningOpen = true }) { Icon(Icons.Default.Refresh, "بروزرسانی سرورها", tint = Mint) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Navy, titleContentColor = Color.White)
            )
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Public, null, tint = Mint)
                            Spacer(Modifier.width(8.dp))
                            Text(location, color = Color.White, modifier = Modifier.weight(1f))
                            TextButton(onClick = { locationOpen = true }) { Text("انتخاب لوکیشن") }
                        }
                        Text(status, color = Muted, fontSize = 12.sp)
                        if (sourceErrors.isNotEmpty()) Text(sourceErrors.joinToString(" • "), color = Color(0xFFFFB86B), fontSize = 10.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { if (!loading) feedWarningOpen = true }, enabled = !loading, modifier = Modifier.weight(1f)) {
                                if (loading) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp) else Icon(Icons.Default.CloudDownload, null)
                                Spacer(Modifier.width(6.dp)); Text("گرفتن سرور جدید")
                            }
                            OutlinedButton(onClick = {
                                if (!measuring && nodes.isNotEmpty()) scope.launch {
                                    measuring = true; status = "در حال سنجش تأخیر TCP سرورها..."
                                    nodes = nodes.map { measurePing(it) }
                                    sortByPing = true
                                    status = "سنجش تمام شد؛ پینگ TCP نمایش داده شده است"
                                    measuring = false
                                }
                            }, enabled = nodes.isNotEmpty() && !measuring, modifier = Modifier.weight(1f)) {
                                if (measuring) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp) else Icon(Icons.Default.Speed, null)
                                Spacer(Modifier.width(5.dp)); Text("تست پینگ")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("نوع سرور", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("همه", "V2Ray", "VLESS", "VMess", "Trojan").forEach { type ->
                        FilterChip(selected = filter == type, onClick = { filter = type }, label = { Text(type, fontSize = 11.sp) })
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Shadowsocks", "OpenVPN", "WireGuard").forEach { type ->
                        FilterChip(selected = filter == type, onClick = { filter = type }, label = { Text(type, fontSize = 11.sp) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { manualConfigOpen = true }) { Icon(Icons.Default.Add, null); Text("افزودن کانفیگ") }
                    Spacer(Modifier.weight(1f))
                    Text("${visibleNodes.size} سرور", color = Color.White, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { sortByPing = !sortByPing; if (sortByPing && nodes.any { it.ping == null }) status = "ابتدا تست پینگ را اجرا کن" }) {
                        Icon(Icons.Default.Sort, null); Text(if (sortByPing) "ترتیب عادی" else "مرتب‌سازی بر اساس پینگ")
                    }
                }
                if (nodes.isEmpty() && !loading) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("هنوز سروری دریافت نشده است. اتصال اینترنت را بررسی و بروزرسانی را انتخاب کن.", color = Muted)
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                        items(visibleNodes, key = { it.id }) { node ->
                            Card(colors = CardDefaults.cardColors(containerColor = if (selectedNodeId == node.id) Color(0xFF17466F) else Panel), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable(enabled = node.supported) { selectedNodeId = node.id }) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(node.protocol + if (!node.supported) "  (فعلاً پشتیبانی اتصال ندارد)" else if (selectedNodeId == node.id) "  ✓ انتخاب‌شده" else "", color = if (node.supported) Mint else Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(node.host, color = Color.White, fontSize = 13.sp)
                                        Text("Port ${node.port}", color = Muted, fontSize = 10.sp)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(node.ping?.let { "${it} ms" } ?: "تست نشده", color = if (node.ping == null) Muted else Mint, fontWeight = FontWeight.Bold)
                                        Text(if (node.ping == null) "TCP latency" else if (node.ping > 900) "کند" else "اندازه‌گیری شد", color = Muted, fontSize = 9.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Button(onClick = {
                            if (engineActive) {
                                context.startService(Intent(context, OmidVpnService::class.java).setAction(OmidVpnService.ACTION_DISCONNECT))
                            } else if (!vpnPermissionGranted) {
                                val permissionIntent = VpnService.prepare(context)
                                if (permissionIntent != null) vpnPermissionLauncher.launch(permissionIntent) else vpnPermissionGranted = true
                            } else {
                                val node = selectedNode
                                if (node == null) status = "ابتدا یک سرور را انتخاب کن" else if (!node.supported) status = "این پروتکل هنوز موتور اتصال ندارد"
                                else try {
                                    val json = SingBoxConfigBuilder.fromShareLink(node.config).toString()
                                    val serviceIntent = Intent(context, OmidVpnService::class.java)
                                        .setAction(OmidVpnService.ACTION_CONNECT)
                                        .putExtra(OmidVpnService.EXTRA_CONFIG, json)
                                        .putExtra(OmidVpnService.EXTRA_NODE, node.host)
                                    ContextCompat.startForegroundService(context, serviceIntent)
                                    engineMessage = "درخواست اتصال ارسال شد"
                                } catch (e: Exception) {
                                    status = "کانفیگ برای اتصال آماده نیست: ${e.message}"
                                }
                            }
                        }, enabled = engineActive || (selectedNode != null && selectedNode.supported), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Power, null); Spacer(Modifier.width(8.dp))
                            Text(if (engineActive) "توقف موتور VPN" else if (!vpnPermissionGranted) "اجازه و اتصال VPN" else "شروع موتور روی سرور منتخب")
                        }
                        Text(engineMessage, color = if (engineActive) Mint else Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                        Text(if (vpnPermissionGranted) "مجوز VPN صادر شده؛ برای اتصال، سرور انتخاب‌شده و کانفیگ معتبر لازم است." else "برای اتصال واقعی، ابتدا مجوز VPN اندروید و سپس کانفیگ پشتیبانی‌شده نیاز است.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceAround) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.Download, null, tint = Mint); Text("دانلود: --", color = Color.White, fontSize = 12.sp) }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.Upload, null, tint = Mint); Text("آپلود: --", color = Color.White, fontSize = 12.sp) }
                        Text(if (engineActive) "sing-box: engine active (not connected)" else "sing-box: stopped", color = if (engineActive) Mint else Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterVertically))
                        }
                    }
                }
            }
        }
    }

    if (feedWarningOpen) AlertDialog(
        onDismissRequest = { feedWarningOpen = false },
        title = { Text("هشدار امنیتی منابع عمومی") },
        text = { Text("کانفیگ‌ها از منابع عمومی و ناشناس دریافت می‌شوند. امنیت سرورها تأیید نشده است؛ در صورت اتصال، ترافیک اینترنت شما از سرور ناشناس عبور خواهد کرد. فقط در صورت پذیرش ریسک ادامه دهید.") },
        confirmButton = { TextButton(onClick = {
            feedWarningOpen = false
            if (!loading) scope.launch {
                loading = true; status = "در حال دریافت کانفیگ‌ها..."
                val result = fetchNodes()
                nodes = result.first.take(20); sourceErrors = result.second
                status = "تعداد ${nodes.size} کانفیگ دریافت شد (حداکثر ۲۰)"
                loading = false
            }
        }) { Text("متوجه‌ام؛ ادامه") } },
        dismissButton = { TextButton(onClick = { feedWarningOpen = false }) { Text("لغو") } }
    )

    if (manualConfigOpen) AlertDialog(
        onDismissRequest = { manualConfigOpen = false },
        title = { Text("افزودن کانفیگ دستی") },
        text = { Column {
            Text("لینک یا متن کانفیگ VLESS، VMess، Trojan، Shadowsocks یا OpenVPN را وارد کنید.")
            OutlinedTextField(value = manualConfigText, onValueChange = { manualConfigText = it }, label = { Text("کانفیگ") }, minLines = 3, maxLines = 6)
        } },
        confirmButton = { TextButton(onClick = {
            val parsed = parseNodes(manualConfigText)
            if (parsed.isNotEmpty()) {
                nodes = (nodes + parsed).distinctBy { it.id }.take(20)
                status = "کانفیگ دستی اضافه شد"
                manualConfigText = ""; manualConfigOpen = false
            } else status = "کانفیگ واردشده قابل‌شناسایی نیست"
        }) { Text("افزودن") } },
        dismissButton = { TextButton(onClick = { manualConfigOpen = false }) { Text("لغو") } }
    )

    if (locationOpen) AlertDialog(
        onDismissRequest = { locationOpen = false },
        title = { Text("انتخاب لوکیشن") },
        text = { Column { listOf("همه کشورها", "هلند", "آلمان", "ترکیه").forEach { item ->
            Row(Modifier.fillMaxWidth().clickable { location = item; locationOpen = false }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = location == item, onClick = { location = item; locationOpen = false }); Text(item)
            }
        } } },
        confirmButton = { TextButton(onClick = { locationOpen = false }) { Text("بستن") } }
    )

    if (settingsOpen) AlertDialog(
        onDismissRequest = { settingsOpen = false },
        title = { Text("تنظیمات OmidVPN") },
        text = { Column {
            Text("منابع عمومی: ${feedUrls.size}")
            Text("تعداد کانفیگ‌های دریافت‌شده: ${nodes.size}")
            Text("پینگ با اتصال TCP اندازه‌گیری می‌شود و معادل ICMP نیست.", color = Muted, fontSize = 12.sp)
            Text("در این نسخه، running فقط راه‌اندازی موتور را نشان می‌دهد؛ اتصال واقعی و عبور ترافیک باید روی دستگاه تأیید شود.", color = Muted, fontSize = 12.sp)
        } },
        confirmButton = { TextButton(onClick = { settingsOpen = false }) { Text("متوجه شدم") } }
    )
}
