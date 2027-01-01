package com.shalu.assistant.ui
import android.content.ClipData
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shalu.assistant.BuildConfig
import com.shalu.assistant.modules.NeuralVoiceController
import androidx.compose.runtime.rememberCoroutineScope
import java.io.File
import kotlinx.coroutines.launch

private val friendlyRoasts=listOf(
 "Dei {name}, un confidence-ku thaniya oru plot pottu registration panna vendiyathu pola irukku! 😂",
 "{name}, un plan ellam Google Maps route maari — start nalla irukkum, destination mattum suspense! 🤣",
 "Nee late-ah varradhu habit illa da {name}, adhu un brand identity! ⏰",
 "Unakku advice kudutha, advice-ke mental stress varudhu da {name}! 😄",
 "{name}, un speed paatha tortoise kooda 'bro, konjam fast' nu sollum! 🐢"
)
@Composable
fun FriendsFunMode(){
 val context=LocalContext.current;val scope=rememberCoroutineScope()
 var friend by remember{mutableStateOf("")};var roast by remember{mutableStateOf("")}
 var index by remember{mutableIntStateOf(0)}
 var audioFile by remember{mutableStateOf<File?>(null)}
 var exporting by remember{mutableStateOf(false)}
 var audioStatus by remember{mutableStateOf("Generate a roast, then create a shareable voice note.")}
 val voice=remember(context){NeuralVoiceController(context)}
 DisposableEffect(voice){onDispose{voice.release()}}
 fun shareAudio(directWhatsApp:Boolean){
  val file=audioFile?:return
  val uri=FileProvider.getUriForFile(context,"${BuildConfig.APPLICATION_ID}.fileprovider",file)
  val mime=if(file.extension.equals("mp3",true))"audio/mpeg" else "audio/wav"
  val send=Intent(Intent.ACTION_SEND).apply{
   type=mime;putExtra(Intent.EXTRA_STREAM,uri)
   clipData=ClipData.newUri(context.contentResolver,"SHALU voice note",uri)
   addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
   if(directWhatsApp)setPackage("com.whatsapp")
  }
  try{context.startActivity(send)}catch(_:Exception){
   val fallback=Intent(Intent.ACTION_SEND).apply{
    type=mime;putExtra(Intent.EXTRA_STREAM,uri)
    clipData=ClipData.newUri(context.contentResolver,"SHALU voice note",uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
   }
   context.startActivity(Intent.createChooser(fallback,"Share voice note"))
  }
 }
 Card(modifier=Modifier.fillMaxWidth()){
  Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Friends Fun Mode",style=MaterialTheme.typography.titleMedium)
   Text("Friendly Trichy-style nakkal only — keep it fun, not hurtful.",style=MaterialTheme.typography.bodySmall)
   OutlinedTextField(friend,{friend=it},label={Text("Friend name (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
   Button(onClick={
    val name=friend.trim().ifBlank{"macha"}
    roast=friendlyRoasts[index%friendlyRoasts.size].replace("{name}",name)
    audioFile?.delete();audioFile=null;audioStatus="New roast ready. Create its voice note below.";index++
   },modifier=Modifier.fillMaxWidth()){Text("😂 Generate friendly roast")}
   if(roast.isNotBlank()){
    Text(roast,style=MaterialTheme.typography.bodyLarge)
    OutlinedButton(onClick={scope.launch{voice.speak(roast,roast.any{it in '\u0B80'..'\u0BFF'})}},
     modifier=Modifier.fillMaxWidth()){Text("🔊 Speak roast")}
    Button(enabled=!exporting,onClick={
     scope.launch{
      exporting=true;audioStatus="Creating voice note…"
      val created=voice.createAudioFile(roast,roast.any{it in '\u0B80'..'\u0BFF'},
       File(context.cacheDir,"shared_audio"),"shalu_friends_${System.currentTimeMillis()}")
      audioFile=created
      audioStatus=if(created!=null)"Voice note ready • ${created.extension.uppercase()} • shareable audio file created."
       else "Could not create audio. Check the installed Android voice or neural voice settings."
      exporting=false
     }
    },modifier=Modifier.fillMaxWidth()){Text(if(exporting)"Creating…" else "🎧 Create voice-note audio file")}
    if(audioFile!=null){
     OutlinedButton(onClick={shareAudio(true)},modifier=Modifier.fillMaxWidth()){Text("🟢 Share directly to WhatsApp")}
     OutlinedButton(onClick={shareAudio(false)},modifier=Modifier.fillMaxWidth()){Text("Share audio to other apps")}
    }
    Text(audioStatus,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary)
    OutlinedButton(onClick={
     val send=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,roast)}
     context.startActivity(Intent.createChooser(send,"Share fun roast"))
    },modifier=Modifier.fillMaxWidth()){Text("Share roast text")}
   }
  }
 }
}
