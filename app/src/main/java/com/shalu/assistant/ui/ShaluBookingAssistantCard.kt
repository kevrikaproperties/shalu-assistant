@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.shalu.assistant.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.shalu.assistant.modules.SpeechInputController
import androidx.core.content.ContextCompat
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.net.URLEncoder

private data class BookingKind(val name:String,val emoji:String)
private val bookingKinds=listOf(BookingKind("Bus","🚌"),BookingKind("Movies","🎬"),BookingKind("Train","🚆"),BookingKind("Flight","✈️"),BookingKind("Food","🍔"),BookingKind("Shopping","🛒"))
private val bookingProviders=mapOf("Bus" to listOf("RedBus","AbhiBus"),"Movies" to listOf("BookMyShow"),"Train" to listOf("IRCTC"),"Flight" to listOf("MakeMyTrip","IndiGo"),"Food" to listOf("Swiggy","Zomato"),"Shopping" to listOf("Amazon","Flipkart"))
private fun bookingPrefs(c:Context)=runCatching{
 val key=MasterKey.Builder(c).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
 EncryptedSharedPreferences.create(c,"shalu_booking_secure",key,EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
}.getOrElse{c.getSharedPreferences("shalu_booking_secure_fallback",Context.MODE_PRIVATE)}

private fun detectBooking(s:String):BookingKind? {
 val x=s.lowercase()
 return when {
  listOf("bus","redbus","abhibus","பஸ்","பேருந்து").any{x.contains(it)}->bookingKinds[0]
  listOf("movie","cinema","bookmyshow","படம்","சினிமா").any{x.contains(it)}->bookingKinds[1]
  listOf("train","irctc","ரயில்","ட்ரெயின்").any{x.contains(it)}->bookingKinds[2]
  listOf("flight","indigo","makemytrip","விமானம்","ஃப்ளைட்").any{x.contains(it)}->bookingKinds[3]
  listOf("food","swiggy","zomato","சாப்பாடு","உணவு").any{x.contains(it)}->bookingKinds[4]
  listOf("shop","amazon","flipkart","வாங்க","பொருள்").any{x.contains(it)}->bookingKinds[5]
  else->null
 }
}

@Composable fun ShaluBookingAssistantCard() {
 val c=LocalContext.current
 val prefs=remember{bookingPrefs(c)}
 var selected by remember{mutableStateOf<BookingKind?>(null)}
 var settingsOpen by remember{mutableStateOf(false)}
 var webUrl by remember{mutableStateOf<String?>(null)}
 var from by remember{mutableStateOf(prefs.getString("from","").orEmpty())}
 var to by remember{mutableStateOf(prefs.getString("to","").orEmpty())}
 var date by remember{mutableStateOf(prefs.getString("date","").orEmpty())}
 var seat by remember{mutableStateOf(prefs.getString("seat","Window").orEmpty())}
 var query by remember{mutableStateOf("")}
 var address by remember{mutableStateOf(prefs.getString("address","").orEmpty())}
 var request by remember{mutableStateOf("")}
 var choices by remember{mutableStateOf(bookingKinds.associate{it.name to prefs.getString("app_"+it.name,bookingProviders[it.name]?.firstOrNull()).orEmpty()})}
 var bookings by remember{mutableStateOf(prefs.getString("my_bookings","").orEmpty())}
 var webView by remember{mutableStateOf<WebView?>(null)}
 fun chooseRequest(raw:String) {
  val kind=detectBooking(raw) ?: return
  selected=kind
  val route=Regex("(?i)(?:from|இருந்து)\\s+(.+?)\\s+(?:to|க்கு|செல்ல)\\s+(.+?)(?=\\s+(?:on|date|today|tomorrow|நாளை|இன்று)|$)").find(raw)
  if(route!=null){from=route.groupValues[1].trim();to=route.groupValues[2].trim()}
  Regex("(?i)\\b(?:today|tomorrow|\\d{1,2}[-/]\\d{1,2}(?:[-/]\\d{2,4})?)\\b|நாளை|இன்று").find(raw)?.value?.let{date=it}
  query=raw
 }
 val speechController=remember(c){SpeechInputController(c)}
 DisposableEffect(speechController){onDispose{speechController.release()}}
 val micPermissionLauncher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
  if(granted) speechController.start(java.util.Locale.getDefault().toLanguageTag(),onResult={spoken->request=spoken;chooseRequest(spoken)},onFailure={android.widget.Toast.makeText(c,it,android.widget.Toast.LENGTH_SHORT).show()},onListening={})
 }
 fun startBookingVoice(){
  if(ContextCompat.checkSelfPermission(c,android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED){
   speechController.start(java.util.Locale.getDefault().toLanguageTag(),onResult={spoken->request=spoken;chooseRequest(spoken)},onFailure={android.widget.Toast.makeText(c,it,android.widget.Toast.LENGTH_SHORT).show()},onListening={})
  } else micPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
 }
 Column(verticalArrangement=Arrangement.spacedBy(11.dp)) {
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text("⚡ SHALU Booking Assistant",color=Color(0xFF75445D),fontWeight=FontWeight.Bold);Text("Tamil / Tanglish / English — type or use voice input.",color=Color(0xFF8A6D7B),style=MaterialTheme.typography.bodySmall)}
   TextButton(onClick={settingsOpen=true}){Text("⚙️ Settings")}
  }
  OutlinedTextField(request,{request=it},modifier=Modifier.fillMaxWidth(),label={Text("Booking request")},placeholder={Text("Chennai to Coimbatore bus tomorrow / நாளைக்கு train")},minLines=2)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
   Button(onClick={if(detectBooking(request)!=null)chooseRequest(request) else android.widget.Toast.makeText(c,"Please mention bus, train, flight, movie, food or shopping",android.widget.Toast.LENGTH_SHORT).show()},modifier=Modifier.weight(1f)){Text("✨ Understand")}
   OutlinedButton(onClick={startBookingVoice()}){Text("🎙️ Speak")}
  }
  bookingKinds.chunked(3).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){row.forEach{kind->Column(Modifier.width(88.dp).clickable{selected=kind;query="";choices=choices.toMutableMap().also{it[kind.name]=prefs.getString("app_"+kind.name,bookingProviders[kind.name]?.firstOrNull()).orEmpty()}},horizontalAlignment=Alignment.CenterHorizontally){Box(Modifier.size(58.dp).background(Brush.linearGradient(when(kind.name){"Bus"->listOf(Color(0xFFE53935),Color(0xFFFFA270));"Movies"->listOf(Color(0xFF6A1B9A),Color(0xFFE040FB));"Train"->listOf(Color(0xFF1565C0),Color(0xFF64B5F6));"Flight"->listOf(Color(0xFF00897B),Color(0xFF80CBC4));"Food"->listOf(Color(0xFFFF6F00),Color(0xFFFFCA28));else->listOf(Color(0xFF263238),Color(0xFF90A4AE))}),CircleShape).padding(3.dp).background(Color.White.copy(alpha=.96f),CircleShape),contentAlignment=Alignment.Center){Text(kind.emoji,style=MaterialTheme.typography.headlineSmall)};Text(kind.name,color=Color(0xFF75445D),fontWeight=FontWeight.Bold);Text(when(kind.name){"Bus"->"RedBus";"Movies"->"BookMyShow";"Train"->"IRCTC";"Flight"->"MakeMyTrip";"Food"->"Swiggy / Zomato";else->"Amazon / Flipkart"},color=Color(0xFF987486),style=MaterialTheme.typography.labelSmall)}}}}
  Text("My Bookings / Orders",fontWeight=FontWeight.Bold,color=Color(0xFF75445D))
  if(bookings.isBlank())Text("Booking confirmations will appear here when matching notifications arrive.",style=MaterialTheme.typography.bodySmall,color=Color(0xFF8A6D7B))
  else bookings.split("\n").filter{it.isNotBlank()}.take(12).forEach{line->Text("• $line",modifier=Modifier.fillMaxWidth().background(Color.White.copy(alpha=.8f),RoundedCornerShape(12.dp)).padding(9.dp),style=MaterialTheme.typography.bodySmall,color=Color(0xFF75445D))}
 }
 selected?.let{kind->
  val providers=bookingProviders[kind.name].orEmpty()
  var expanded by remember(kind.name){mutableStateOf(false)}
  AlertDialog(onDismissRequest={selected=null},title={Text("${kind.emoji} ${kind.name} booking")},text={
   Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
    ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=it}){
     OutlinedTextField(choices[kind.name].orEmpty(),{},readOnly=true,modifier=Modifier.menuAnchor().fillMaxWidth(),label={Text("Preferred app")},trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(expanded)})
     ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){providers.forEach{p->DropdownMenuItem(text={Text(p)},onClick={choices=choices.toMutableMap().also{it[kind.name]=p};expanded=false})}}
    }
    if(kind.name in listOf("Bus","Train","Flight")){OutlinedTextField(from,{from=it},label={Text("From")});OutlinedTextField(to,{to=it},label={Text("To")});OutlinedTextField(date,{date=it},label={Text("Date")});OutlinedTextField(seat,{seat=it},label={Text("Seat / class")})}
    else{OutlinedTextField(query,{query=it},label={Text(if(kind.name=="Movies")"Movie name" else if(kind.name=="Food")"Food / item" else "Product")});OutlinedTextField(date,{date=it},label={Text("Date / preference")});if(kind.name in listOf("Food","Shopping"))OutlinedTextField(address,{address=it},label={Text("Delivery address")})}
    Text("Payment and OTP remain under your control.",color=Color(0xFF438A65),style=MaterialTheme.typography.bodySmall)
   }
  },confirmButton={Button(onClick={
   val provider=choices[kind.name].orEmpty()
   prefs.edit().putString("from",from).putString("to",to).putString("date",date).putString("seat",seat).putString("address",address).putString("app_"+kind.name,provider).apply()
   val term=URLEncoder.encode(if(kind.name in listOf("Bus","Train","Flight"))"$from $to $date $seat" else "$query $date","UTF-8")
   webUrl=when(provider){"AbhiBus"->"https://www.abhibus.com/";"IRCTC"->"https://www.irctc.co.in/nget/train-search";"IndiGo"->"https://www.goindigo.in/";"BookMyShow"->"https://in.bookmyshow.com/explore/movies";"Zomato"->"https://www.zomato.com/";"Flipkart"->"https://www.flipkart.com/search?q=$term";"MakeMyTrip"->"https://www.makemytrip.com/flight/search?itinerary=$term";"Swiggy"->"https://www.swiggy.com/search?query=$term";else->when(kind.name){"Bus"->"https://www.redbus.in/bus-tickets/$term";"Train"->"https://www.irctc.co.in/nget/train-search";"Flight"->"https://www.makemytrip.com/flight/search?itinerary=$term";"Movies"->"https://in.bookmyshow.com/explore/movies";"Food"->"https://www.swiggy.com/search?query=$term";else->"https://www.amazon.in/s?k=$term"}}
   selected=null
  }){Text("Prepare booking")}},dismissButton={TextButton(onClick={selected=null}){Text("Cancel")}})
 }
 if(settingsOpen){
  AlertDialog(onDismissRequest={settingsOpen=false},title={Text("Booking Process Settings")},text={
   Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
    Text("Preferred app by category",fontWeight=FontWeight.Bold)
    bookingKinds.forEach{kind->
     var expanded by remember(kind.name){mutableStateOf(false)}
     ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=it}){
      OutlinedTextField(choices[kind.name].orEmpty(),{},readOnly=true,modifier=Modifier.menuAnchor().fillMaxWidth(),label={Text(kind.name)},trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(expanded)})
      ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){bookingProviders[kind.name].orEmpty().forEach{p->DropdownMenuItem(text={Text(p)},onClick={choices=choices.toMutableMap().also{it[kind.name]=p};expanded=false})}}
     }
    }
    OutlinedTextField(from,{from=it},label={Text("Default From")});OutlinedTextField(to,{to=it},label={Text("Default To")});OutlinedTextField(seat,{seat=it},label={Text("Seat / class")});OutlinedTextField(address,{address=it},label={Text("Delivery address")})
   }
  },confirmButton={Button(onClick={val e=prefs.edit().putString("from",from).putString("to",to).putString("seat",seat).putString("address",address);choices.forEach{(k,v)->e.putString("app_"+k,v)};e.apply();settingsOpen=false}){Text("Save preferences")}},dismissButton={TextButton(onClick={settingsOpen=false}){Text("Close")}})
 }
 webUrl?.let{url->
  AlertDialog(onDismissRequest={webView?.destroy();webView=null;webUrl=null},title={Text("SHALU checkout assistant")},text={
   Column(Modifier.fillMaxWidth().height(470.dp)){
    Text("Tap Autofill to fill recognised profile fields. Payment and OTP are never filled.",style=MaterialTheme.typography.bodySmall)
    Button(onClick={
     val name=prefs.getString("profile_name","").orEmpty();val phone=prefs.getString("profile_phone","").orEmpty();val email=prefs.getString("profile_email","").orEmpty();val addr=prefs.getString("address","").orEmpty()
     val js="""(function(){var v={name:${org.json.JSONObject.quote(name)},phone:${org.json.JSONObject.quote(phone)},email:${org.json.JSONObject.quote(email)},address:${org.json.JSONObject.quote(addr)}};document.querySelectorAll('input:not([type=password]):not([autocomplete*=cc-]),textarea').forEach(function(e){var k=((e.name||'')+' '+(e.id||'')+' '+(e.placeholder||'')+' '+(e.autocomplete||'')).toLowerCase();var x=/phone|mobile|tel/.test(k)?v.phone:/email/.test(k)?v.email:/address|street/.test(k)?v.address:/name|first|last/.test(k)?v.name:'';if(x){e.focus();e.value=x;e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));}});return 'Profile autofill complete';})()"""
     webView?.evaluateJavascript(js,null)
    },modifier=Modifier.fillMaxWidth()){Text("Autofill profile")}
    AndroidView(modifier=Modifier.fillMaxSize(),factory={ctx->WebView(ctx).apply{layoutParams=ViewGroup.LayoutParams(-1,-1);settings.javaScriptEnabled=true;settings.domStorageEnabled=true;webViewClient=WebViewClient();webView=this;loadUrl(url)}},update={webView=it})
   }
  },confirmButton={TextButton(onClick={webView?.destroy();webView=null;webUrl=null}){Text("Close")}},dismissButton={TextButton(onClick={c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)));webUrl=null}){Text("Open app")}})
 }
}
