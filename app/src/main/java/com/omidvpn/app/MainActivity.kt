package com.omidvpn.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OmidVpnScreen() }
    }
}

private val Navy = Color(0xFF071320)
private val Panel = Color(0xFF101F30)
private val Mint = Color(0xFF36E0B2)
private val Muted = Color(0xFF91A6BA)

@Composable
fun OmidVpnScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = context.getSharedPreferences("omidvpn", 0)
    var connected by remember { mutableStateOf(false) }
    var selectedServer by remember { mutableStateOf("Amsterdam, Netherlands") }
    var protocol by remember { mutableStateOf("Auto") }
    var showServers by remember { mutableStateOf(false) }
    var showSources by remember { mutableStateOf(false) }
    var showProtocols by remember { mutableStateOf(false) }
    var urlText by remember { mutableStateOf("") }
    var labelText by remember { mutableStateOf("") }
    var sources by remember {
        mutableStateOf(prefs.getStringSet("custom_sources", emptySet())?.toList() ?: emptyList())
    }
    val publicSources = listOf(
        "Au1rxx/free-vpn-subscriptions",
        "shahin8920/Free-Configs",
        "morpheusadam/v2ray-config",
        "VPN Gate public list"
    )

    MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Navy, surface = Panel)) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF081725), Navy, Color(0xFF050C14)))
            )
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("OMID VPN", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                        Text("Secure connection • Made simple", color = Muted, fontSize = 11.sp)
                    }
                    IconButton(onClick = { showSources = true }) {
                        Icon(imageVector = Icons.Default.Link, contentDescription = "Sources", tint = Mint)
                    }
                }
                Spacer(Modifier.height(26.dp))
                Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                    MapDots(Modifier.fillMaxSize())
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (connected) "CONNECTED (DEMO)" else "READY TO CONNECT",
                            color = if (connected) Mint else Color.White,
                            fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
                        )
                        Spacer(Modifier.height(18.dp))
                        Box(
                            Modifier.size(194.dp).border(1.dp, Mint.copy(alpha = .22f), CircleShape)
                                .padding(13.dp).border(1.dp, Mint.copy(alpha = .10f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier.size(150.dp).clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(Color(0xFF1D4051), Color(0xFF102638), Color(0xFF0A1725))))
                                    .border(2.dp, Mint.copy(alpha = .85f), CircleShape)
                                    .clickable { connected = !connected },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(imageVector = Icons.Default.PowerSettingsNew, contentDescription = "Connect", tint = Mint, modifier = Modifier.size(48.dp))
                                    Spacer(Modifier.height(5.dp))
                                    Text(if (connected) "DISCONNECT" else "CONNECT", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = .95f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().clickable { showServers = true }
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🌐", fontSize = 32.sp)
                        Spacer(Modifier.width(13.dp))
                        Column(Modifier.weight(1f)) {
                            Text("SELECTED LOCATION", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
                            Text(selectedServer, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("Free server source", color = Mint, fontSize = 11.sp)
                        }
                        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "Open", tint = Muted)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    InfoCard("PROTOCOL", protocol, Icons.Default.Shield, Modifier.weight(1f)) { showProtocols = true }
                    InfoCard("LATENCY", "-- ms", Icons.Default.Speed, Modifier.weight(1f)) { showServers = true }
                }
                Spacer(Modifier.height(12.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().clickable { showSources = true }
                ) {
                    Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.CloudDownload, contentDescription = "Sources", tint = Mint)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Server sources", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("${publicSources.size} public sources • ${sources.size} custom links", color = Muted, fontSize = 11.sp)
                        }
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add source", tint = Mint)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text("Preview app — no active VPN tunnel yet", color = Muted, fontSize = 10.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    BottomItem("Home", Icons.Default.Home, Mint)
                    BottomItem("Locations", Icons.Default.Public, Muted)
                    BottomItem("Settings", Icons.Default.Settings, Muted)
                }
                Spacer(Modifier.height(12.dp))
            }

            if (showServers) {
                AlertDialog(
                    onDismissRequest = { showServers = false },
                    title = { Text("Choose location") },
                    text = {
                        Column {
                            listOf("Amsterdam, Netherlands", "Frankfurt, Germany", "Istanbul, Türkiye", "Custom link").forEach { server ->
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        selectedServer = server
                                        showServers = false
                                    }.padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(server, Modifier.weight(1f))
                                    if (selectedServer == server) {
                                        Icon(imageVector = Icons.Default.Check, contentDescription = "Selected", tint = Mint)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showServers = false }) { Text("Close") } }
                )
            }

            if (showProtocols) {
                AlertDialog(
                    onDismissRequest = { showProtocols = false },
                    title = { Text("Select protocol") },
                    text = {
                        Column {
                            listOf("Auto", "WireGuard", "VLESS", "OpenVPN").forEach { item ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = protocol == item, onClick = { protocol = item })
                                    Text(item)
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showProtocols = false }) { Text("Done") } }
                )
            }

            if (showSources) {
                AlertDialog(
                    onDismissRequest = { showSources = false },
                    title = { Text("Manage server sources") },
                    text = {
                        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                            Text("Public GitHub sources", fontWeight = FontWeight.Bold)
                            publicSources.forEach { source ->
                                Text("• $source", fontSize = 12.sp, color = Muted, modifier = Modifier.padding(vertical = 3.dp))
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("Add your own subscription or config link", fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = labelText, onValueChange = { labelText = it }, label = { Text("Label (optional)") }, singleLine = true)
                            OutlinedTextField(value = urlText, onValueChange = { urlText = it }, label = { Text("URL or config text") }, placeholder = { Text("https://… or paste config") }, minLines = 2)
                            Button(
                                onClick = {
                                    if (urlText.trim().isNotEmpty()) {
                                        sources = sources + ((labelText.trim().ifBlank { "My source" }) + "|" + urlText.trim())
                                        prefs.edit().putStringSet("custom_sources", sources.toSet()).apply()
                                        urlText = ""
                                        labelText = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Save source") }
                            Spacer(Modifier.height(10.dp))
                            Text("Saved links", fontWeight = FontWeight.Bold)
                            if (sources.isEmpty()) Text("No custom links saved.", color = Muted)
                            sources.forEach { item ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.substringBefore("|"), Modifier.weight(1f), fontSize = 13.sp)
                                    IconButton(onClick = {
                                        sources = sources - item
                                        prefs.edit().putStringSet("custom_sources", sources.toSet()).apply()
                                    }) {
                                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF7373))
                                    }
                                }
                            }
                            Text("Saved on this phone. Importing/parsing configs and VPN tunnel are not implemented in this preview.", color = Muted, fontSize = 11.sp)
                        }
                    },
                    confirmButton = { TextButton(onClick = { showSources = false }) { Text("Done") } }
                )
            }
        }
    }
}

@Composable
private fun MapDots(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val rows = 16
        val cols = 30
        for (r in 0 until rows) for (c in 0 until cols) {
            val x = size.width * (c + .5f) / cols
            val y = size.height * (r + .5f) / rows
            val nx = c.toFloat() / cols
            val ny = r.toFloat() / rows
            val land = ny > .22f && ny < .78f &&
                ((nx < .34f && ny < .65f) || (nx > .43f && nx < .75f && ny > .25f && ny < .68f) || (nx > .78f && ny < .48f))
            if (land) drawCircle(Mint.copy(alpha = .10f), radius = 2.dp.toPx(), center = androidx.compose.ui.geometry.Offset(x, y))
        }
        drawCircle(Mint.copy(alpha = .10f), radius = size.minDimension * .42f, style = Stroke(width = 1.dp.toPx()))
    }
}

@Composable
private fun InfoCard(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier.clickable { onClick() }, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = title, tint = Mint, modifier = Modifier.size(23.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BottomItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(imageVector = icon, contentDescription = label, tint = color)
        Text(label, color = color, fontSize = 10.sp)
    }
}
