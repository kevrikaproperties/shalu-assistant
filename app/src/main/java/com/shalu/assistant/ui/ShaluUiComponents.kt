package com.shalu.assistant.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
private val Pink=Color(0xFFFF4D94);private val Purple=Color(0xFF8B5CF6);private val Green=Color(0xFF10B981)
@Composable fun ShaluLogoBadge(){Row(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF2A1C3B)).padding(horizontal=13.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically){Text("SHALU",color=Color.White,fontWeight=FontWeight.Bold);Text(" ♥ ",color=Pink,fontSize=17.sp);Text("Personal AI • v2.1",color=Color(0xFFDCCBEA),fontSize=10.sp)}}
@Composable fun ShaluHeroFrame(portrait:@Composable ()->Unit){Box(Modifier.fillMaxWidth().height(244.dp).shadow(18.dp,RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(Pink,Purple)),RoundedCornerShape(30.dp)).padding(3.dp)){Box(Modifier.fillMaxSize().clip(RoundedCornerShape(27.dp))){portrait()};Row(Modifier.align(Alignment.BottomStart).padding(12.dp).clip(RoundedCornerShape(50)).background(Color(0xEE181126)).padding(horizontal=12.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(8.dp).background(Green,RoundedCornerShape(50)));Spacer(Modifier.width(7.dp));Text("Listening...",color=Color(0xFF7CF5C3),fontSize=12.sp,fontWeight=FontWeight.SemiBold)}}}
@Composable fun ShaluNeonGreeting(){Text("Today, Nish ♥",fontSize=27.sp,fontWeight=FontWeight.Bold,color=Color(0xFFFFEAF3))}
@Composable fun CompactCallControlCard(calls:Boolean,ringVoice:Boolean,message:Boolean,autoReply:Boolean,onCalls:(Boolean)->Unit,onRingVoice:(Boolean)->Unit,onMessage:(Boolean)->Unit,onAutoReply:(Boolean)->Unit){val active=calls||ringVoice||message||autoReply;Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xCC2A203B)).border(1.dp,Brush.linearGradient(listOf(Pink,Purple)),RoundedCornerShape(24.dp)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Call & Voice Hub",color=Color.White,fontWeight=FontWeight.SemiBold);Text(if(active)"ACTIVE" else "OFF",color=if(active)Green else Color.LightGray,fontSize=10.sp,modifier=Modifier.background(Color.White.copy(.08f),RoundedCornerShape(50)).padding(8.dp))};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){Hub("Calls",calls,onCalls,Modifier.weight(1f));Hub("Ring Voice",ringVoice,onRingVoice,Modifier.weight(1f));Hub("Message",message,onMessage,Modifier.weight(1f));Hub("Auto Reply",autoReply,onAutoReply,Modifier.weight(1f))}}}
@Composable private fun Hub(s:String,v:Boolean,cb:(Boolean)->Unit,mod:Modifier){Column(mod.height(68.dp).shadow(5.dp,RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(if(v)Brush.linearGradient(listOf(Pink,Purple)) else Brush.linearGradient(listOf(Color(0xFF44324F),Color(0xFF30253F)))).clickable{cb(!v)},horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Text(if(v)"●" else "○",color=Color.White);Text(s,color=Color.White,fontSize=9.sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center,maxLines=1)}}
@Composable fun ShaluQuickActions(onHey:()->Unit,onBooking:()->Unit,onMessages:()->Unit){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){Pill("♥","Hey Shalu",onHey,Modifier.weight(1f));Pill("⌁","Booking",onBooking,Modifier.weight(1f));Pill("✉","Messages",onMessages,Modifier.weight(1f))}}
@Composable private fun Pill(i:String,s:String,cb:()->Unit,mod:Modifier){Surface(modifier=mod.shadow(4.dp,RoundedCornerShape(50)).clickable(onClick=cb),shape=RoundedCornerShape(50),color=Color(0xFF342641)){Row(Modifier.padding(horizontal=6.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){Text(i,color=Pink);Spacer(Modifier.width(3.dp));Text(s,color=Color.White,fontSize=10.sp,fontWeight=FontWeight.SemiBold,maxLines=1)}}}