package com.omidvpn.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() { override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { OmidApp() } } }

@Composable fun OmidApp() {
    val bg = Color(0xFF08121F); val card = Color(0xFF101F30); val teal = Color(0xFF35E0B2); val muted = Color(0xFF8CA0B6)
    var connected by remember { mutableStateOf(false) }; var server by remember { mutableStateOf("هلند · آمستردام") }; var showServers by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = darkColorScheme(primary=teal, background=bg, surface=card)) {
      Surface(color=bg, modifier=Modifier.fillMaxSize()) {
       Column(Modifier.fillMaxSize().padding(horizontal=22.dp, vertical=24.dp), horizontalAlignment=Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) { Text("OMID VPN", color=Color.White, fontSize=24.sp, fontWeight=FontWeight.Bold); Text("اتصال امن، ساده و سریع", color=muted, fontSize=12.sp) }
          Icon(Icons.Default.Settings, contentDescription="تنظیمات", tint=muted)
        }
        Spacer(Modifier.height(36.dp)); Text(if(connected) "متصل شدی (نمایشی)" else "آماده اتصال", color=if(connected) teal else Color.White, fontSize=20.sp, fontWeight=FontWeight.SemiBold)
        Spacer(Modifier.height(22.dp))
        Box(Modifier.size(224.dp).border(1.dp,teal.copy(alpha=.35f),CircleShape).padding(16.dp).border(1.dp,teal.copy(alpha=.2f),CircleShape), contentAlignment=Alignment.Center) {
          Box(Modifier.size(164.dp).background(if(connected) teal.copy(alpha=.2f) else Color(0xFF122B3B),CircleShape).border(2.dp,teal,CircleShape).clickable { connected=!connected }, contentAlignment=Alignment.Center) {
            Column(horizontalAlignment=Alignment.CenterHorizontally) { Icon(Icons.Default.PowerSettingsNew,contentDescription="اتصال", tint=teal, modifier=Modifier.size(56.dp)); Text(if(connected) "قطع" else "اتصال",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold) }
          }
        }
        Spacer(Modifier.height(26.dp))
        Card(colors=CardDefaults.cardColors(containerColor=card),shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth().clickable { showServers=true }) {
          Row(Modifier.padding(18.dp),verticalAlignment=Alignment.CenterVertically) {
            Text("🇳🇱",fontSize=30.sp); Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { Text("سرور انتخاب‌شده",color=muted,fontSize=12.sp); Text(server,color=Color.White,fontWeight=FontWeight.Bold,fontSize=17.sp) }; Icon(Icons.Default.KeyboardArrowDown,tint=teal)
          }
        }
        Spacer(Modifier.height(14.dp)); Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
          InfoTile("پروتکل","WireGuard",Modifier.weight(1f),card,muted,Color.White); InfoTile("پینگ","-- ms",Modifier.weight(1f),card,muted,Color.White)
        }
        Spacer(Modifier.weight(1f)); Text("نسخه آزمایشی · اتصال واقعی VPN فعال نیست",color=muted,fontSize=11.sp,textAlign=TextAlign.Center); Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) { NavItem("خانه",Icons.Default.Home,teal); NavItem("سرورها",Icons.Default.Public,muted); NavItem("تنظیمات",Icons.Default.Settings,muted) }
       }
       if(showServers) AlertDialog(onDismissRequest={showServers=false},title={Text("انتخاب سرور")},text={Column { listOf("هلند · آمستردام","آلمان · فرانکفورت","ترکیه · استانبول").forEach { Text(it,Modifier.fillMaxWidth().clickable { server=it;showServers=false }.padding(12.dp)) } }},confirmButton={TextButton(onClick={showServers=false}){Text("بستن")}})
      }
    }
}
@Composable fun InfoTile(title:String,value:String,modifier:Modifier,bg:Color,muted:Color,fg:Color){Card(modifier,colors=CardDefaults.cardColors(containerColor=bg),shape=RoundedCornerShape(16.dp)){Column(Modifier.padding(16.dp)){Text(title,color=muted,fontSize=12.sp);Text(value,color=fg,fontWeight=FontWeight.Bold,fontSize=16.sp)}}}
@Composable fun NavItem(title:String,icon: androidx.compose.ui.graphics.vector.ImageVector,color:Color){Column(horizontalAlignment=Alignment.CenterHorizontally){Icon(icon,contentDescription=title,tint=color);Text(title,color=color,fontSize=11.sp)}}