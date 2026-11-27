package com.omidvpn.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() { override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { OmidApp() } } }

@Composable fun OmidApp() {
 val bg=Color(0xFF08121F); val card=Color(0xFF101F30); val teal=Color(0xFF35E0B2); val muted=Color(0xFF8CA0B6)
 val context=androidx.compose.ui.platform.LocalContext.current; val prefs=context.getSharedPreferences("omidvpn",0)
 var connected by remember { mutableStateOf(false) }; var server by remember { mutableStateOf("هلند · آمستردام") }; var protocol by remember { mutableStateOf("WireGuard") }
 var showServers by remember { mutableStateOf(false) }; var showSources by remember { mutableStateOf(false) }; var newUrl by remember { mutableStateOf("") }; var newLabel by remember { mutableStateOf("") }
 var savedSources by remember { mutableStateOf(prefs.getStringSet("sources", emptySet())?.toList() ?: emptyList()) }
 val automaticSources=listOf("GitHub · Au1rxx/free-vpn-subscriptions","GitHub · shahin8920/Free-Configs","GitHub · morpheusadam/v2ray-config","GitHub · VPN Gate mirror")
 MaterialTheme(colorScheme=darkColorScheme(primary=teal,background=bg,surface=card)) {
  Surface(color=bg,modifier=Modifier.fillMaxSize()) {
   Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=22.dp,vertical=24.dp),horizontalAlignment=Alignment.CenterHorizontally) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) { Column(Modifier.weight(1f)){Text("OMID VPN",color=Color.White,fontSize=24.sp,fontWeight=FontWeight.Bold);Text("اتصال امن، ساده و سریع",color=muted,fontSize=12.sp)};IconButton(onClick={showSources=true}){Icon(Icons.Default.Link,color=teal,contentDescription="منابع")} }
    Spacer(Modifier.height(24.dp));Text(if(connected)"متصل (نمایشی)" else "آماده اتصال",color=if(connected)teal else Color.White,fontSize=20.sp,fontWeight=FontWeight.SemiBold)
    Spacer(Modifier.height(18.dp))
    Box(Modifier.size(218.dp).border(1.dp,teal.copy(alpha=.35f),CircleShape).padding(15.dp).border(1.dp,teal.copy(alpha=.2f),CircleShape),contentAlignment=Alignment.Center) { Box(Modifier.size(164.dp).background(if(connected)teal.copy(alpha=.2f) else Color(0xFF122B3B),CircleShape).border(2.dp,teal,CircleShape).clickable{connected=!connected},contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.PowerSettingsNew,contentDescription="اتصال",tint=teal,modifier=Modifier.size(54.dp));Text(if(connected)"قطع" else "اتصال",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)}}}
    Spacer(Modifier.height(24.dp))
    Card(colors=CardDefaults.cardColors(containerColor=card),shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth().clickable{showServers=true}) { Row(Modifier.padding(18.dp),verticalAlignment=Alignment.CenterVertically){Text("🇳🇱",fontSize=30.sp);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text("سرور انتخاب‌شده",color=muted,fontSize=12.sp);Text(server,color=Color.White,fontWeight=FontWeight.Bold,fontSize=17.sp)};Icon(Icons.Default.KeyboardArrowDown,tint=teal)} }
    Spacer(Modifier.height(12.dp));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){InfoTile("پروتکل",protocol,Modifier.weight(1f),card,muted,Color.White);InfoTile("منابع",""+(automaticSources.size+savedSources.size),Modifier.weight(1f),card,muted,Color.White)}
    Spacer(Modifier.height(14.dp));OutlinedButton(onClick={showSources=true},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp)){Icon(Icons.Default.AddLink,contentDescription=null);Spacer(Modifier.width(8.dp));Text("مدیریت منابع و افزودن لینک سرور")}
    Spacer(Modifier.height(20.dp));Text("نسخه پیش‌نمایش · تونل VPN هنوز پیاده‌سازی نشده",color=muted,fontSize=11.sp,textAlign=TextAlign.Center);Spacer(Modifier.height(18.dp));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){NavItem("خانه",Icons.Default.Home,teal);NavItem("سرورها",Icons.Default.Public,muted);NavItem("منابع",Icons.Default.Link,muted)}
   }
   if(showServers) AlertDialog(onDismissRequest={showServers=false},title={Text("انتخاب سرور / پروتکل")},text={Column{listOf("هلند · آمستردام","آلمان · فرانکفورت","ترکیه · استانبول","سرور شخصی / لینک").forEach{Text(it,Modifier.fillMaxWidth().clickable{server=it;showServers=false}.padding(10.dp))};Spacer(Modifier.height(8.dp));Text("نوع پروتکل",fontWeight=FontWeight.Bold);listOf("WireGuard","VLESS","OpenVPN").forEach{Row(verticalAlignment=Alignment.CenterVertically){RadioButton(protocol==it,onClick={protocol=it});Text(it)}}}},confirmButton={TextButton(onClick={showServers=false}){Text("تأیید")}})
   if(showSources) AlertDialog(onDismissRequest={showSources=false},title={Text("منابع سرور")},text={Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState())){Text("منابع عمومی (نمونه)",fontWeight=FontWeight.Bold);automaticSources.forEach{Text("• "+it,color=muted,fontSize=12.sp,modifier=Modifier.padding(vertical=3.dp))};Spacer(Modifier.height(12.dp));Text("لینک اختصاصی / اشتراک",fontWeight=FontWeight.Bold);OutlinedTextField(value=newLabel,onValueChange={newLabel=it},label={Text("نام منبع (اختیاری)")},singleLine=true);OutlinedTextField(value=newUrl,onValueChange={newUrl=it},label={Text("لینک سرور یا Subscription")},placeholder={Text("https://... یا کانفیگ")},minLines=2);Button(onClick={if(newUrl.trim().isNotEmpty()){val entry=(newLabel.trim().ifBlank{"منبع شخصی"})+"|"+newUrl.trim();savedSources=savedSources+entry;prefs.edit().putStringSet("sources",savedSources.toSet()).apply();newUrl="";newLabel=""}},modifier=Modifier.fillMaxWidth()){Text("ذخیره لینک")};Spacer(Modifier.height(10.dp));Text("لینک‌های ذخیره‌شده",fontWeight=FontWeight.Bold);if(savedSources.isEmpty())Text("هنوز لینکی اضافه نکردی.",color=muted);savedSources.forEach{item->Row(verticalAlignment=Alignment.CenterVertically){Text(item.substringBefore("|"),Modifier.weight(1f),fontSize=13.sp);IconButton(onClick={savedSources=savedSources-item;prefs.edit().putStringSet("sources",savedSources.toSet()).apply()}){Icon(Icons.Default.Delete,color=Color(0xFFFF7777),contentDescription="حذف")}}};Text("لینک‌ها روی گوشی ذخیره می‌شوند. واکشی و اتصال واقعی به منابع نیاز به موتور VPN دارد.",color=muted,fontSize=11.sp)}},confirmButton={TextButton(onClick={showSources=false}){Text("تمام")}})
  }
 }
}
@Composable fun InfoTile(title:String,value:String,modifier:Modifier,bg:Color,muted:Color,fg:Color){Card(modifier,colors=CardDefaults.cardColors(containerColor=bg),shape=RoundedCornerShape(16.dp)){Column(Modifier.padding(16.dp)){Text(title,color=muted,fontSize=12.sp);Text(value,color=fg,fontWeight=FontWeight.Bold,fontSize=16.sp)}}}
@Composable fun NavItem(title:String,icon:androidx.compose.ui.graphics.vector.ImageVector,color:Color){Column(horizontalAlignment=Alignment.CenterHorizontally){Icon(icon,contentDescription=title,tint=color);Text(title,color=color,fontSize=11.sp)}}
