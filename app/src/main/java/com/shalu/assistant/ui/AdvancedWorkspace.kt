package com.shalu.assistant.ui
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.shalu.assistant.modules.GeminiChatEngine
import com.shalu.assistant.ui.NeuralVoiceSettingsCard
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.shalu.assistant.modules.BluetoothAudioRouter
import com.shalu.assistant.services.ShaluAccessibilityService
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.biometric.BiometricManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.shalu.assistant.core.BiometricGate
import com.shalu.assistant.modules.ShaluModulePrefs
import com.shalu.assistant.services.ShaluWakeWordService
import com.shalu.assistant.data.ReminderRepository
import com.shalu.assistant.reminders.ReminderScheduler
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.net.URLEncoder
@Composable
fun ShaluWorkspaceTabs(personalContent: @Composable () -> Unit) {
    val context = LocalContext.current
    var destination by remember { mutableIntStateOf(0) }
    var moreExpanded by remember { mutableStateOf(false) }
    val shaluBadge = remember(context) {
        context.resources.getIdentifier("shalu_cute_smart", "drawable", context.packageName)
            .takeIf { it != 0 } ?: context.resources.getIdentifier("shalu_avatar_main", "drawable", context.packageName)
    }
    val labels = listOf("Today", "Chat", "Explore", "Daily", "Shalu", "Office", "Loans", "Settings")
    val glyphs = listOf("⌂", "♡", "✦", "✓", "☺", "▦", "⌂", "⚙")
    val primary = listOf(0, 1, 2, 3, 4)
    val background = Brush.verticalGradient(listOf(Color(0xFFFFEAF2), Color(0xFFFFF7FA), Color(0xFFF9F1F7)))
    Column(
        Modifier.fillMaxSize()
            .background(background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (destination) {
                0 -> personalContent()
                1 -> Column(Modifier.fillMaxSize().padding(12.dp)) {
                    Text("SHALU • Personal", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF91486D))
                    ChatPanel(userId = FirebaseAuth.getInstance().currentUser?.uid.orEmpty())
                }
                2 -> Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Explore", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF91486D))
                    Text("Small ideas and tools to grow together.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(listOf("Lists and debates", "Food and drink", "Personality traits", "Travel and vacation")) { item ->
                            val tileColor = when (item) {
                                "Lists and debates" -> Color(0xFFECE5FA)
                                "Food and drink" -> Color(0xFFFFE8DE)
                                "Personality traits" -> Color(0xFFE4F2E8)
                                else -> Color(0xFFFFEFCF)
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth().height(164.dp),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(containerColor = tileColor),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(
                                    Modifier.fillMaxSize().padding(16.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        when (item) {
                                            "Lists and debates" -> "💬"
                                            "Food and drink" -> "🍓"
                                            "Personality traits" -> "🌱"
                                            else -> "✈️"
                                        },
                                        style = MaterialTheme.typography.headlineMedium
                                    )
                                    Text(item, color = Color(0xFF493B48), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                3 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Our List", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF91486D))
                    var selected by remember { mutableIntStateOf(0) }
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("To do", "Completed").forEachIndexed { i, label ->
                            SegmentedButton(selected = selected == i, onClick = { selected = i }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                        }
                    }
                    Card(shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Care routines", style = MaterialTheme.typography.titleMedium)
                            Text("Morning check-in • Hydration • Stretch break • Wind-down")
                            LinearProgressIndicator(progress = { 0.35f }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    B1DailyPanel()
                    B2FoodDietCoachCard()
                }
                4 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Your Companion", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF91486D))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ShaluAvatar("wave", Modifier.size(180.dp)) }
                    Text("A warm Tamil, Tanglish and English companion.")
                    CompanionCallEntry()
                    B1CompanionPanel()
                    NeuralVoiceSettingsCard()
                    VoiceControlSuite(onNavigate = { requested ->
                        destination = when (requested.trim().lowercase()) {
                            "today", "home" -> 0
                            "chat" -> 1
                            "tools", "explore", "explore / tools" -> 2
                            "daily", "our list", "our list / daily" -> 3
                            "companion", "voice" -> 4
                            "office", "office crm", "crm" -> 5
                            "loans", "bank loans" -> 6
                            "settings", "control" -> 7
                            else -> destination
                        }
                    })
                }
                5 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { B1CrmTools(); KevrikaCrmWorkspace() }
                6 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) { BankLoanDirectory() }
                else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Settings & Control", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF91486D))
                    MasterControlDashboard()
                }
            }
        }
        NavigationBar(
            containerColor = Color(0xFFFFFBFD),
            contentColor = Color(0xFF80536A),
            tonalElevation = 8.dp
        ) {
            primary.forEach { index ->
                NavigationBarItem(
                    selected = destination == index,
                    onClick = { destination = index },
                    icon = {
                        if (index == 4 && shaluBadge != 0) {
                            Box(Modifier.size(30.dp).background(
                                Brush.linearGradient(listOf(Color(0xFFFF8FB2), Color(0xFFCE9DEB))), CircleShape
                            ).padding(2.dp).background(Color.White, CircleShape).padding(1.dp)) {
                                Image(painter = painterResource(shaluBadge), contentDescription = "Cute Shalu badge",
                                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
                            }
                        } else Text(glyphs[index], style = MaterialTheme.typography.titleLarge)
                    },
                    label = { Text(labels[index], style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    alwaysShowLabel = true
                )
            }
            NavigationBarItem(
                selected = destination in 5..7,
                onClick = { moreExpanded = true },
                icon = { Text("•••", style = MaterialTheme.typography.titleMedium) },
                label = { Text("More", style = MaterialTheme.typography.labelSmall) },
                alwaysShowLabel = true
            )
            DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                listOf(5, 6, 7).forEach { index ->
                    DropdownMenuItem(
                        text = { Text(labels[index]) },
                        onClick = { destination = index; moreExpanded = false }
                    )
                }
            }
        }
    }
}
@Composable fun MasterControlDashboard(){
 val c=LocalContext.current
 var call by remember{mutableStateOf(ShaluModulePrefs.enabled(c,"call_management"))}
 var wa by remember{mutableStateOf(ShaluModulePrefs.enabled(c,"whatsapp_screening"))}
 var notice by remember{mutableStateOf(ShaluModulePrefs.enabled(c,"notification_read_aloud"))}
 var wake by remember{mutableStateOf(ShaluModulePrefs.enabled(c,"wake_word"))}
 var booking by remember{mutableStateOf(ShaluModulePrefs.enabled(c,"booking_assistant",true))}
 var emotion by remember{mutableStateOf(ShaluModulePrefs.enabled(c,"emotional_reminders",true))}
 var blocked by remember{mutableStateOf(ShaluModulePrefs.blockedPackages(c).joinToString(","))}
 var callAlert by remember{mutableStateOf(ShaluModulePrefs.string(c,"call_alert_template","Incoming call from {caller}. You can answer or reject using your phone controls."))}
 var msg by remember{mutableStateOf("Android controls device authentication and background permissions.")}
 var bluetoothStatus by remember { mutableStateOf("Checking Bluetooth route…") }
 var headsetCommand by remember { mutableStateOf("No headset media-button event yet.") }
 val bluetoothRouter = remember(c) {
  BluetoothAudioRouter(c, onHeadsetPlay = { headsetCommand = "Headset play button received." },
   onHeadsetPause = { headsetCommand = "Headset pause button received." })
 }
 val bluetoothPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
  bluetoothStatus = if (granted) bluetoothRouter.refresh() else "Bluetooth permission denied; routing unavailable."
 }
 DisposableEffect(bluetoothRouter) { onDispose { bluetoothRouter.release() } }
 val bluetoothPermissionGranted = android.os.Build.VERSION.SDK_INT < 31 ||
  ContextCompat.checkSelfPermission(c, android.Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED
 LaunchedEffect(bluetoothPermissionGranted) {
  if (bluetoothPermissionGranted) bluetoothStatus = runCatching { bluetoothRouter.refresh() }.getOrElse { "Bluetooth status unavailable: ${it.localizedMessage}" }
 }
 var denialCount by remember{mutableIntStateOf(0)}
 val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
  if (granted) { ShaluModulePrefs.setEnabled(c, "wake_word", true); val i=Intent(c,ShaluWakeWordService::class.java); if(android.os.Build.VERSION.SDK_INT>=26)c.startForegroundService(i) else c.startService(i); wake=true }
  else { wake=false; ShaluModulePrefs.setEnabled(c, "wake_word", false); msg="Microphone permission denied; wake-word remains off." }
 }
 fun set(k:String,v:Boolean)=ShaluModulePrefs.setEnabled(c,k,v)
 AdvancedSection("Bluetooth audio & microphone routing") {
  Text(bluetoothStatus)
  Text(headsetCommand, style = MaterialTheme.typography.bodySmall)
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
   OutlinedButton(onClick = {
    if (!bluetoothPermissionGranted && android.os.Build.VERSION.SDK_INT >= 31) bluetoothPermission.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
    else bluetoothStatus = runCatching { bluetoothRouter.refresh() }.getOrElse { "Bluetooth status unavailable: ${it.localizedMessage}" }
   }) { Text("Detect device") }
   Button(enabled = bluetoothPermissionGranted, onClick = {
    bluetoothStatus = if (bluetoothRouter.connectForCommunication()) bluetoothRouter.refresh() + " • communication route requested"
     else "No compatible Bluetooth communication device is available."
   }) { Text("Route call / mic") }
   OutlinedButton(onClick = { bluetoothRouter.restoreDefaultRoute(); bluetoothStatus = "Default audio route restored." }) { Text("Reset") }
  }
  Text("Android chooses supported Bluetooth profiles. A2DP is for media output; SCO / BLE headset routes depend on device and OS support. SHALU cannot force a profile the phone does not expose.", style = MaterialTheme.typography.bodySmall)
 }
 AdvancedSection("Master Control • All modules"){
  ModuleSwitch("Call management announcements",call){call=it;set("call_management",it)}
  ModuleSwitch("WhatsApp notification privacy filter",wa){wa=it;set("whatsapp_screening",it)}
  ModuleSwitch("Notification read-aloud",notice){notice=it;set("notification_read_aloud",it)}
  ModuleSwitch("Hi Shalu wake-word",wake){ enabled -> if(enabled && ContextCompat.checkSelfPermission(c, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) { micPermission.launch(android.Manifest.permission.RECORD_AUDIO) } else { wake=enabled; set("wake_word",enabled); val i=Intent(c,ShaluWakeWordService::class.java); if(enabled) try { if(android.os.Build.VERSION.SDK_INT>=26)c.startForegroundService(i) else c.startService(i) } catch(_:Exception) { wake=false;set("wake_word",false);msg="Could not start microphone service. Check Android restrictions." } else c.stopService(i) } }
  ModuleSwitch("Shopping & booking assistant",booking){booking=it;set("booking_assistant",it)}
  ModuleSwitch("Emotional reminders",emotion){emotion=it;set("emotional_reminders",it)}
  Divider()
  Text("Block notification apps by package ID (comma-separated).")
  OutlinedTextField(blocked,{blocked=it},label={Text("Blocked package IDs")},modifier=Modifier.fillMaxWidth())
  OutlinedTextField(callAlert,{callAlert=it},label={Text("Custom call voice alert (use {caller})")},modifier=Modifier.fillMaxWidth())
  OutlinedButton(onClick={ShaluModulePrefs.setString(c,"call_alert_template",callAlert);msg="Custom call announcement saved."}){Text("Save call announcement")}
  OutlinedButton(onClick={ShaluModulePrefs.setBlockedPackages(c,blocked.split(",").map{it.trim()}.filter{it.isNotBlank()}.toSet());msg="Privacy list saved."}){Text("Save notification privacy list")}
  OutlinedButton(onClick={
   val a=c as? AppCompatActivity
   if(a==null)msg="Open SHALU activity to authenticate." else{
    val result=BiometricManager.from(c).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
    if(result!=BiometricManager.BIOMETRIC_SUCCESS)msg="Set up device biometrics or screen lock in Android Settings."
    else BiometricGate.authenticate(a){ok->if(ok){denialCount=0;msg="Device authentication succeeded."}else{denialCount++;msg=when(denialCount){1->"Access denied. Nice try 😄 Shalu is still locked.";2->"Second attempt? The security aunty has noticed. 🔐";3->"Three strikes! Even the plot documents need more proof. 😂";else->"Access remains denied. Please authenticate with your device lock."}}}
   }
  }){Text("Verify device biometric / screen lock")}
  OutlinedButton(onClick = {
   runCatching { c.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    .onFailure { msg = "Could not open Accessibility Settings." }
  }) { Text("Enable optional lock-screen service") }
  OutlinedButton(onClick = {
   msg = if (ShaluAccessibilityService.lockScreen()) "Android lock-screen action requested."
    else "Enable SHALU in Android Accessibility Settings first (Android 9+)."
  }) { Text("Lock device screen now") }
  Text("The accessibility service is optional and user-enabled. It can request Android's lock-screen action only; waking/unlocking still requires your device PIN, pattern or biometric.", style = MaterialTheme.typography.bodySmall)
  Text(msg,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary)
  Text("Voice-print is not secure authentication: recordings can be replayed or spoofed. Android PIN/biometric checks cannot be bypassed. Incoming-call announcements depend on the Call Screening role. Android restricts background microphone starts, call-log access, missed/rejected-call detection and custom ringtone interception. Notification Access must be enabled in Android Settings.",style=MaterialTheme.typography.bodySmall)
 }
}
@Composable private fun ModuleSwitch(label:String,checked:Boolean,onChange:(Boolean)->Unit){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Text(label,Modifier.weight(1f));Switch(checked,onChange)}}
@Composable private fun KevrikaPropertiesTab(){
 val c=LocalContext.current;val scope=rememberCoroutineScope();val uid=FirebaseAuth.getInstance().currentUser?.uid
 var plot by remember{mutableIntStateOf(1)};var state by remember{mutableStateOf("Available")}
 var name by remember{mutableStateOf("")};var phone by remember{mutableStateOf("")};var interest by remember{mutableStateOf("Residential plot")};var follow by remember{mutableStateOf("Tomorrow")}
 var status by remember{mutableStateOf("KEVRIKA PROPERTIES • Official workspace")}
 var leads by remember{mutableStateOf(c.getSharedPreferences("kevrika_crm",Context.MODE_PRIVATE).getStringSet("leads",emptySet())?.toList().orEmpty())}
 var dial by remember{mutableStateOf<String?>(null)}
 LaunchedEffect(uid, leads) {
  if (!uid.isNullOrBlank() && leads.isNotEmpty()) {
   runCatching {
    leads.forEach { record ->
     val fields=record.split("|")
     FirebaseFirestore.getInstance().collection("users").document(uid).collection("leads").document("local_${record.hashCode()}").set(mapOf("name" to fields.getOrNull(0).orEmpty(),"phone" to fields.getOrNull(1).orEmpty(),"interest" to fields.getOrNull(2).orEmpty(),"followUp" to fields.getOrNull(3).orEmpty(),"plotNumber" to (fields.getOrNull(4)?.toIntOrNull() ?: 0),"plotStatus" to fields.getOrNull(5).orEmpty(),"createdAtMillis" to System.currentTimeMillis())).await()
    }
   }
  }
 }
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text("KEVRIKA PROPERTIES",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
  Text("Official real-estate workspace • 100-plot layout • CRM • follow-up")
  Card{Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Interactive 100-plot schematic",style=MaterialTheme.typography.titleMedium)
   Text("Illustrative layout only; use the approved survey plan for actual allocation.")
   LazyVerticalGrid(GridCells.Fixed(5),Modifier.fillMaxWidth().height(360.dp),userScrollEnabled=false){
    items((1..100).toList()){p->Surface(Modifier.padding(3.dp).height(50.dp).clickable{plot=p},color=if(plot==p)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,shape=MaterialTheme.shapes.small){Box(contentAlignment=Alignment.Center){Text("$p",fontWeight=FontWeight.Bold,color=if(plot==p)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)}}}
   }
   Text("Selected plot: $plot")
   Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("Available","Booked","Registered").forEach{FilterChip(state==it,{state=it},{Text(it)})}}
   Text("Status: $state")
  }}
  Card{Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("CRM • Capture lead",style=MaterialTheme.typography.titleMedium)
   OutlinedTextField(name,{name=it},label={Text("Customer name")},modifier=Modifier.fillMaxWidth())
   OutlinedTextField(phone,{phone=it},label={Text("Phone number")},modifier=Modifier.fillMaxWidth())
   OutlinedTextField(interest,{interest=it},label={Text("Interested in")},modifier=Modifier.fillMaxWidth())
   OutlinedTextField(follow,{follow=it},label={Text("Follow-up due")},modifier=Modifier.fillMaxWidth())
   Button(enabled=name.isNotBlank()&&phone.isNotBlank(),onClick={
    val record=listOf(name.trim(),phone.trim(),interest.trim(),follow.trim(),plot.toString(),state).joinToString("|")
    leads=(leads+record).distinct();c.getSharedPreferences("kevrika_crm",Context.MODE_PRIVATE).edit().putStringSet("leads",leads.toSet()).apply()
    val n=name.trim();val ph=phone.trim();val interestValue=interest.trim();val followValue=follow.trim();val plotValue=plot;val stateValue=state
    scope.launch{
     runCatching{
      val due=System.currentTimeMillis()+24L*60L*60L*1000L
      val reminderRepo=ReminderRepository(c)
      val reminderId=reminderRepo.add("Follow up with $n • $ph",due)
      ReminderScheduler.schedule(c,reminderId,"Follow up with $n",due,false)
      if(!uid.isNullOrBlank())FirebaseFirestore.getInstance().collection("users").document(uid).collection("leads").document("local_${record.hashCode()}").set(mapOf("name" to n,"phone" to ph,"interest" to interestValue,"followUp" to followValue,"plotNumber" to plotValue,"plotStatus" to stateValue,"createdAtMillis" to System.currentTimeMillis())).await()
     }.onSuccess{status="Lead saved; a follow-up reminder was scheduled. Cloud sync attempted."}.onFailure{status="Lead saved locally; follow-up/cloud sync needs retry: ${it.localizedMessage}"}
    }
    name="";phone=""
   }){Text("Save lead & follow-up")}
   Text(status,style=MaterialTheme.typography.bodySmall)
  }}
  Card{Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
   Text("Follow-up queue",style=MaterialTheme.typography.titleMedium)
   if(leads.isEmpty())Text("No leads yet.")
   leads.takeLast(20).forEach{r->val p=r.split("|");Text("${p.getOrNull(0).orEmpty()} • ${p.getOrNull(1).orEmpty()}");Text("Follow-up: ${p.getOrNull(3).orEmpty()} • Plot ${p.getOrNull(4).orEmpty()}");OutlinedButton(onClick = {dial=p.getOrNull(1).orEmpty()}){Text("Prepare follow-up call")};Divider()}
  }}
 }
 if(dial!=null)AlertDialog(onDismissRequest = {dial=null},title={Text("Confirm follow-up call")},text={Text("SHALU opens the dialler. You must tap Call yourself.")},confirmButton={TextButton(onClick = {val n=dial.orEmpty();dial=null;c.startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:"+Uri.encode(n))))}){Text("Open dialler")}},dismissButton={TextButton(onClick = {dial=null}){Text("Cancel")}})
}
@Composable fun BookingAssistantSection(){
 val c=LocalContext.current
 if (!ShaluModulePrefs.enabled(c, "booking_assistant", true)) {
  AdvancedSection("Shopping & booking assistant") { Text("This module is switched off in Master Control.") }
  return
 }
 var category by remember{mutableStateOf("Flights")};var query by remember{mutableStateOf("")}
 var address by remember{mutableStateOf(c.getSharedPreferences("shalu_booking",0).getString("address","").orEmpty())}
 var contact by remember{mutableStateOf(c.getSharedPreferences("shalu_booking",0).getString("contact","").orEmpty())}
 var confirm by remember{mutableStateOf(false)};var status by remember{mutableStateOf("Compare options; SHALU never pays or checks out automatically.")}
 val cats=listOf("Flights","Buses","Movies","Hotels","Shopping")
 AdvancedSection("Shopping & booking assistant"){
  Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){cats.forEach{FilterChip(category==it,{category=it},{Text(it)})}}
  OutlinedTextField(query,{query=it},label={Text("Search or compare")},modifier=Modifier.fillMaxWidth())
  OutlinedTextField(address,{address=it},label={Text("Saved address (this device)")},modifier=Modifier.fillMaxWidth())
  OutlinedTextField(contact,{contact=it},label={Text("Saved contact (this device)")},modifier=Modifier.fillMaxWidth())
  OutlinedButton(onClick = {c.getSharedPreferences("shalu_booking",0).edit().putString("address",address).putString("contact",contact).apply();status="Address and contact saved locally."}){Text("Save address & contact")}
  Button(enabled=query.isNotBlank(),onClick = {val q=URLEncoder.encode("$category $query compare prices","UTF-8");c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/search?q=$q")));status="Provider search opened. Compare price, date, cancellation and reviews."}){Text("Search & compare")}
  OutlinedButton(enabled=query.isNotBlank(),onClick = {confirm=true}){Text("Review before checkout")}
  Text(status,style=MaterialTheme.typography.bodySmall)
 }
 if(confirm)AlertDialog(onDismissRequest = {confirm=false},title={Text("Explicit checkout confirmation")},text={Text("SHALU will not enter payment details, submit a booking or pay. Review the provider, total price, dates and cancellation policy. You complete payment yourself on the provider's secure page.")},confirmButton={TextButton(onClick = {confirm=false;val q=URLEncoder.encode("$category $query official booking","UTF-8");c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/search?q=$q")))}){Text("Confirm & open provider search")}},dismissButton={TextButton(onClick = {confirm=false}){Text("Cancel")}})
}

@Composable
private fun AdvancedSection(title: String, content: @Composable ColumnScope.() -> Unit) {
 Card(Modifier.fillMaxWidth()) {
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = {
   Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
   content()
  })
 }
}

@Composable
fun EnglishMessageTranslator() {
 val context=LocalContext.current
 val scope=rememberCoroutineScope()
 var source by remember{mutableStateOf("")}
 var result by remember{mutableStateOf("")}
 var loading by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf("")}
 AdvancedSection("Tamil / Tanglish → polished English") {
  OutlinedTextField(source,{source=it},label={Text("Enter Tamil, Tanglish or mixed text")},modifier=Modifier.fillMaxWidth())
  Button(enabled=source.isNotBlank()&&!loading,onClick={
   loading=true;error="";result=""
   scope.launch{runCatching{GeminiChatEngine().translateToEnglish(source)}.onSuccess{result=it}.onFailure{error=it.localizedMessage?: "Translation unavailable" };loading=false}
  }){Text(if(loading)"Translating…" else "Convert to natural English")}
  if(result.isNotBlank()){Text(result);OutlinedButton(onClick={val i=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,result)};context.startActivity(Intent.createChooser(i,"Share English message"))}){Text("Share English message")}}
  if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
  Text("AI translation requires network access. Review names, numbers and business details before sending.",style=MaterialTheme.typography.bodySmall)
 }
}
