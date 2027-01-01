package com.shalu.assistant.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.shalu.assistant.modules.CrmAttachmentStore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private data class CrmSite(val id:String,val name:String,val plots:Int,val location:String,val price:String)
private val crmSites = (1..24).map { i ->
    CrmSite("site_%02d".format(i), "Site %02d".format(i), 100, "Edit location", "Enter price")
}
private val AvailableGreen = Color(0xFF159B62)
private val BookedAmber = Color(0xFFE99A24)
private val RegisteredPurple = Color(0xFF7650B8)
private fun plotColor(status:String) = when(status) {
    "Booked" -> BookedAmber
    "Registered" -> RegisteredPurple
    else -> AvailableGreen
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KevrikaCrmWorkspace() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    val prefs = remember { context.getSharedPreferences("kevrika_crm_v2", Context.MODE_PRIVATE) }
    var selectedSite by remember { mutableStateOf(crmSites.first()) }
    var stage by remember { mutableIntStateOf(0) }
    var siteName by remember { mutableStateOf(prefs.getString("siteName_${crmSites.first().id}", "").orEmpty()) }
    var siteLocation by remember { mutableStateOf(prefs.getString("siteLocation_${crmSites.first().id}", "").orEmpty()) }
    var sitePrice by remember { mutableStateOf(prefs.getString("sitePrice_${crmSites.first().id}", "").orEmpty()) }
    var totalPlots by remember { mutableStateOf(prefs.getString("totalPlots_${crmSites.first().id}", "100").orEmpty()) }
    var plotArea by remember { mutableStateOf(prefs.getString("plotArea_${crmSites.first().id}", "").orEmpty()) }
    var facing by remember { mutableStateOf(prefs.getString("facing_${crmSites.first().id}", "").orEmpty()) }
    var projectNote by remember { mutableStateOf(prefs.getString("projectNote_${crmSites.first().id}", "").orEmpty()) }
    var bankPreapproved by remember { mutableStateOf(prefs.getBoolean("loan_preapproved_${crmSites.first().id}", false)) }
    var customer by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var plotNo by remember { mutableStateOf("1") }
    var customerStage by remember { mutableStateOf("New") }
    var note by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf(prefs.getString("lat_${crmSites.first().id}","").orEmpty()) }
    var longitude by remember { mutableStateOf(prefs.getString("lng_${crmSites.first().id}","").orEmpty()) }
    var photos by remember { mutableStateOf(prefs.getString("photos_${selectedSite.id}","").orEmpty().split("|").filter{it.isNotBlank()}) }
    var status by remember { mutableStateOf("Local cache ready • Cloud sync when signed in") }
    var records by remember { mutableStateOf(prefs.getStringSet("customers", emptySet())?.toList().orEmpty()) }
    var selectedForShare by remember { mutableStateOf<Set<String>>(emptySet()) }
    var shareName by remember { mutableStateOf(true) }
    var sharePhone by remember { mutableStateOf(true) }
    var shareStage by remember { mutableStateOf(true) }
    var shareSitePlot by remember { mutableStateOf(true) }
    var shareNotes by remember { mutableStateOf(false) }
    var shareAllDetails by remember { mutableStateOf(false) }
    fun shareCustomers(entries: List<List<String>>) {
        val fields = buildList {
            if (shareName) add("Name")
            if (sharePhone) add("Phone")
            if (shareStage) add("Stage")
            if (shareSitePlot) add("Site / Plot")
            if (shareNotes) add("Notes")
        }
        val message = entries.joinToString("\n\n") { f ->
            buildList {
                if (shareName && f.size > 0) add("Name: ${f[0]}")
                if (sharePhone && f.size > 1) add("Phone: ${f[1]}")
                if (shareSitePlot && f.size > 3) add("Site / Plot: ${f[2]} / ${f[3]}")
                if (shareStage && f.size > 4) add("Stage: ${f[4]}")
                if (shareNotes && f.size > 5) add("Notes: ${f[5]}")
            }.joinToString("\n")
        }
        if (message.isNotBlank()) {
            val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "KEVRIKA PROPERTIES • Customer details\n\n$message") }
            context.startActivity(Intent.createChooser(send, "Share customer details"))
        }
    }
    var uploadedDocuments by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val siteId = selectedSite.id
            uris.forEach { uri -> runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            photos = (photos + uris.map(Uri::toString)).distinct()
            prefs.edit().putString("photos_$siteId", photos.joinToString("|")).apply()
            scope.launch {
                if (uid.isNullOrBlank()) { status = "Photos saved locally • sign in to upload"; return@launch }
                uris.forEach { uri ->
                    runCatching { CrmAttachmentStore.upload(context, uid, uri, siteId) }
                        .onSuccess { uploaded ->
                            photos = photos.map { if (it == uri.toString()) uploaded.downloadUrl else it }
                            prefs.edit().putString("photos_$siteId", photos.joinToString("|")).apply()
                            status = "Uploaded ${uploaded.name}"
                        }
                        .onFailure { status = "Photo kept locally • upload failed: ${it.localizedMessage ?: "Try again"}" }
                }
            }
        }
    }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri -> runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            val leadId = "crm_${phone.hashCode()}"
            scope.launch {
                if (uid.isNullOrBlank()) { status = "Sign in before uploading booking/registration documents"; return@launch }
                uris.forEach { uri ->
                    runCatching { CrmAttachmentStore.upload(context, uid, uri, selectedSite.id, leadId) }
                        .onSuccess { uploaded ->
                            uploadedDocuments = uploadedDocuments + (uploaded.name to uploaded.downloadUrl)
                            status = "Uploaded document: ${uploaded.name}"
                        }
                        .onFailure { status = "Document upload failed: ${it.localizedMessage ?: "Try again"}" }
                }
            }
        }
    }
    fun saveRecord(stageName:String) {
        val entry = listOf(customer.trim(),phone.trim(),selectedSite.id,plotNo.trim(),stageName,note.trim(),System.currentTimeMillis().toString()).joinToString("|")
        records = (records.filterNot { it.split("|").getOrNull(1)==phone.trim() } + entry)
        prefs.edit().putStringSet("customers", records.toSet()).apply()
        customerStage = stageName
        scope.launch {
            runCatching {
                if (!uid.isNullOrBlank()) {
                    val db = FirebaseFirestore.getInstance()
                    db.collection("users").document(uid).collection("leads").document("crm_${phone.hashCode()}").set(
                        mapOf("name" to customer.trim(),"phone" to phone.trim(),"siteId" to selectedSite.id,
                            "plotNumber" to plotNo.toIntOrNull(),"stage" to stageName,"note" to note,
                            "updatedAtMillis" to System.currentTimeMillis())
                    ).await()
                    if (stageName == "Booking" || stageName == "Registration") {
                        db.collection("users").document(uid).collection("sites").document(selectedSite.id)
                            .collection("plots").document(plotNo).set(mapOf("status" to if(stageName=="Booking") "Booked" else "Registered","customerPhone" to phone.trim())).await()
                    }
                }
                status = "Saved locally" + if(uid.isNullOrBlank()) " • sign in for cloud sync" else " • Cloud Synced"
            }.onFailure { status = "Offline Saved • Cloud sync will retry" }
        }
    }
    Column(Modifier.fillMaxSize().imePadding().padding(12.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("KEVRIKA PROPERTIES", style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.Bold, color=MaterialTheme.colorScheme.primary)
        Text("24 site slots • local-first CRM • plot pipeline", style=MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            crmSites.forEach { site ->
                FilterChip(selectedSite.id==site.id,{
                    selectedSite=site
                    photos=prefs.getString("photos_${site.id}","").orEmpty().split("|").filter{it.isNotBlank()}
                    siteName=prefs.getString("siteName_${site.id}","").orEmpty()
                    siteLocation=prefs.getString("siteLocation_${site.id}","").orEmpty()
                    sitePrice=prefs.getString("sitePrice_${site.id}","").orEmpty()
                    totalPlots=prefs.getString("totalPlots_${site.id}","100").orEmpty()
                    plotArea=prefs.getString("plotArea_${site.id}","").orEmpty()
                    facing=prefs.getString("facing_${site.id}","").orEmpty()
                    projectNote=prefs.getString("projectNote_${site.id}","").orEmpty()
                    bankPreapproved=prefs.getBoolean("loan_preapproved_${site.id}",false)
                    latitude=prefs.getString("lat_${site.id}","").orEmpty()
                    longitude=prefs.getString("lng_${site.id}","").orEmpty()
                }, label={Text(site.name)})
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(selectedSite.name, style=MaterialTheme.typography.titleLarge)
                OutlinedTextField(siteName,{siteName=it},label={Text("Site name (optional edit)")},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(siteLocation,{siteLocation=it},label={Text("Location")},modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(totalPlots,{totalPlots=it},label={Text("Total plots")},modifier=Modifier.weight(1f))
                    OutlinedTextField(sitePrice,{sitePrice=it},label={Text("Price / sq.ft")},modifier=Modifier.weight(1f))
                }
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text("Available",color=AvailableGreen,fontWeight=FontWeight.Bold)
                    Text("Booked",color=BookedAmber,fontWeight=FontWeight.Bold)
                    Text("Registered",color=RegisteredPurple,fontWeight=FontWeight.Bold)
                }
                Text("Plot layout (illustrative until actual survey layout is uploaded)")
                LazyVerticalGrid(GridCells.Fixed(5),Modifier.fillMaxWidth().height(210.dp),userScrollEnabled=false) {
                    items((1..(totalPlots.toIntOrNull()?.coerceIn(1,100) ?: 100)).toList()) { p ->
                        val record = records.firstOrNull { it.split("|").getOrNull(2)==selectedSite.id && it.split("|").getOrNull(3)==p.toString() }
                        val s = record?.split("|")?.getOrNull(4).orEmpty()
                        Box(Modifier.padding(3.dp).height(34.dp).background(plotColor(if(s=="Booking") "Booked" else if(s=="Registration") "Registered" else "Available"),RoundedCornerShape(8.dp)).clickable{plotNo=p.toString()},contentAlignment=Alignment.Center) {
                            Text("$p",color=Color.White,fontWeight=FontWeight.Bold)
                        }
                    }
                }
                Text("Legend: 🟢 Available   🟠 Booked   🟣 Registered",style=MaterialTheme.typography.bodySmall)
                OutlinedTextField(plotArea,{plotArea=it.filter(Char::isDigit)},label={Text("Typical plot area (sq.ft)")},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(facing,{facing=it},label={Text("Facing (e.g. East / North)")},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(projectNote,{projectNote=it},label={Text("DTCP / project note (optional)")},modifier=Modifier.fillMaxWidth())
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Checkbox(checked=bankPreapproved,onCheckedChange={bankPreapproved=it})
                    Text("Lender pre-approval confirmed for this site")
                }
                if(bankPreapproved) Text("🏦 Bank pre-approval marked • confirm expiry and conditions with lender",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)
                OutlinedButton(onClick={
                    prefs.edit()
                        .putString("siteName_${selectedSite.id}",siteName)
                        .putString("siteLocation_${selectedSite.id}",siteLocation)
                        .putString("sitePrice_${selectedSite.id}",sitePrice)
                        .putString("totalPlots_${selectedSite.id}",totalPlots)
                        .putString("plotArea_${selectedSite.id}",plotArea)
                        .putString("facing_${selectedSite.id}",facing)
                        .putString("projectNote_${selectedSite.id}",projectNote)
                        .putBoolean("loan_preapproved_${selectedSite.id}",bankPreapproved)
                        .apply()
                    status="Saved ${selectedSite.name} details locally."
                }) { Text("Save site details") }
                val availablePlots = (1..(totalPlots.toIntOrNull()?.coerceIn(1,100) ?: 100)).filter { number ->
                    val savedStage = records.firstOrNull { it.split("|").getOrNull(2)==selectedSite.id && it.split("|").getOrNull(3)==number.toString() }?.split("|")?.getOrNull(4)
                    savedStage != "Booking" && savedStage != "Registration"
                }
                OutlinedButton(enabled=availablePlots.isNotEmpty(),onClick={
                    val title = siteName.ifBlank { selectedSite.name }
                    val locationText = siteLocation.ifBlank { "Location to be confirmed" }
                    val rate = sitePrice.ifBlank { "Contact for rate" }
                    val numericRate = sitePrice.replace(",", "").toDoubleOrNull()
                    val numericArea = plotArea.toDoubleOrNull()
                    val totalPrice = if(numericRate != null && numericArea != null) "₹" + "%.0f".format(numericRate * numericArea) else "Confirm actual plot area and rate"
                    val plotsText = availablePlots.joinToString(", ")
                    val mapLink = if(latitude.toDoubleOrNull()!=null && longitude.toDoubleOrNull()!=null) "\nLocation: https://www.google.com/maps?q=$latitude,$longitude" else ""
                    val shareText = buildString {
                        append("KEVRIKA PROPERTIES • $title\n")
                        append("Available plots: $plotsText\n")
                        append("Plot No: $plotNo • Sq.ft: ${plotArea.ifBlank { "Confirm per plot" }} • Facing: ${facing.ifBlank { "Confirm" }}\n")
                        append("Rate: ₹$rate / sq.ft\n")
                        append("Total price: $totalPrice\n")
                        append("Location: $locationText")
                        if(projectNote.isNotBlank()) append("\nNote: $projectNote")
                        append(mapLink)
                    }
                    val localLayout = photos.firstOrNull { runCatching { Uri.parse(it).scheme == "content" }.getOrDefault(false) }
                    val send = Intent(Intent.ACTION_SEND).apply {
                        if(localLayout != null) {
                            type = "image/*"
                            putExtra(Intent.EXTRA_STREAM, Uri.parse(localLayout))
                            putExtra(Intent.EXTRA_TEXT, shareText)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        } else {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                    }
                    context.startActivity(Intent.createChooser(send,"Share available plots"))
                }) { Text("Share available plots & site details") }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Site photos & GPS",style=MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick={photoPicker.launch(arrayOf("image/*"))}){Text("＋ Add entrance / roads / layout photos")}
                Text("Selected photos: ${photos.size}")
                photos.forEachIndexed { i, uri ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Photo ${i+1}: ${Uri.parse(uri).lastPathSegment ?: "Site image"}")
                        AsyncImage(model = Uri.parse(uri), contentDescription = "Site photo ${i+1}", modifier = Modifier.fillMaxWidth().height(110.dp), contentScale = ContentScale.Crop)
                    }
                }
                OutlinedTextField(latitude,{latitude=it},label={Text("Latitude")},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(longitude,{longitude=it},label={Text("Longitude")},modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(enabled=latitude.toDoubleOrNull()!=null && longitude.toDoubleOrNull()!=null,onClick={
                        prefs.edit().putString("lat_${selectedSite.id}",latitude).putString("lng_${selectedSite.id}",longitude).apply()
                        val i=Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/maps?q=$latitude,$longitude"));context.startActivity(i)
                    }){Text("Open in Maps")}
                    OutlinedButton(enabled=latitude.isNotBlank()&&longitude.isNotBlank(),onClick={
                        val i=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,"Site location: https://www.google.com/maps?q=$latitude,$longitude")}
                        context.startActivity(Intent.createChooser(i,"Share site location"))
                    }){Text("Share")}
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Customer pipeline",style=MaterialTheme.typography.titleMedium)
                val stages=listOf("New","Follow-up","Booking","Registration")
                TabRow(selectedTabIndex=stage) { stages.forEachIndexed { i,s ->
                    val count = records.count { it.split("|").getOrNull(4) == s }
                    Tab(stage==i,{stage=i},text={Text("$s • $count")})
                } }
                OutlinedTextField(customer,{customer=it},label={Text("Customer name")},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(phone,{phone=it},label={Text("Phone")},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(plotNo,{plotNo=it},label={Text("Linked plot number")},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(note,{note=it},label={Text(if(stage==2) "Booking amount / receipt note" else if(stage==3) "Registration / sale deed note" else "Follow-up note")},modifier=Modifier.fillMaxWidth())
                val stageName=stages[stage]
                Button(enabled=customer.isNotBlank()&&phone.isNotBlank(),onClick={saveRecord(stageName)}){Text("Save in $stageName")}
                if(stage>=2) OutlinedButton(onClick={documentPicker.launch(arrayOf("application/pdf","image/*","application/vnd.openxmlformats-officedocument.wordprocessingml.document","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))}){Text(if(stage==2)"Attach booking receipt" else "Attach sale deed / document")}
                uploadedDocuments.forEach { (name, url) ->
                    TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) { Text("Open: $name") }
                }
                val stageRecords = records.mapNotNull { r -> r.split("|").takeIf { it.size>=7 && it[4]==stageName } }.takeLast(30)
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        shareName = true; sharePhone = true; shareStage = false; shareSitePlot = false; shareNotes = false
                        shareCustomers(stageRecords)
                    }, enabled = stageRecords.isNotEmpty()) { Text("Name & Phone Only") }
                    OutlinedButton(onClick = {
                        shareName = true; sharePhone = true; shareStage = true; shareSitePlot = true; shareNotes = true
                        shareCustomers(stageRecords)
                    }, enabled = stageRecords.isNotEmpty()) { Text("Full Details") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = selectedForShare.containsAll(stageRecords.map { it.joinToString("|") }), onCheckedChange = { checked ->
                        selectedForShare = if (checked) selectedForShare + stageRecords.map { it.joinToString("|") } else selectedForShare - stageRecords.map { it.joinToString("|") }.toSet()
                    })
                    Text("Select all in $stageName")
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { shareCustomers(stageRecords.filter { selectedForShare.contains(it.joinToString("|")) }) },
                        enabled = stageRecords.any { selectedForShare.contains(it.joinToString("|")) }) { Text("Share selected") }
                }
                stageRecords.forEach { f ->
                    val key = f.joinToString("|")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = selectedForShare.contains(key), onCheckedChange = { checked ->
                            selectedForShare = if (checked) selectedForShare + key else selectedForShare - key
                        })
                        Column(Modifier.weight(1f)) {
                            Text("${f[0]} • ${f[1]}", style=MaterialTheme.typography.bodyMedium)
                            Text("${f[2]} / Plot ${f[3]} • ${f[4]}", style=MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { shareCustomers(listOf(f)) }) { Text("Share") }
                    }
                }
                Text("Field selection for custom share", style=MaterialTheme.typography.titleSmall)
                Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(shareName,{shareName=it}); Text("Name"); Checkbox(sharePhone,{sharePhone=it}); Text("Phone") }
                Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(shareStage,{shareStage=it}); Text("Stage"); Checkbox(shareSitePlot,{shareSitePlot=it}); Text("Site & plot") }
                Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(shareNotes,{shareNotes=it}); Text("Follow-up notes") }
                OutlinedButton(enabled=stageRecords.isNotEmpty(), onClick={shareCustomers(stageRecords.filter { selectedForShare.contains(it.joinToString("|")) }.ifEmpty { stageRecords.take(1) })}) { Text("Share chosen fields") }
            }
        }
        Text(status,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary)
    }
}
