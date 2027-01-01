package com.shalu.assistant.data
import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Independent Room files: Just Us and Work never share a local chat table. */
@Database(entities=[ChatMessageEntity::class],version=1,exportSchema=false)
abstract class JustUsChatDatabase:RoomDatabase(){
 abstract fun chatMessageDao():ChatMessageDao
 companion object{
  @Volatile private var instance:JustUsChatDatabase?=null
  fun get(context:Context):JustUsChatDatabase=instance?: synchronized(this){
   instance?:Room.databaseBuilder(context.applicationContext,JustUsChatDatabase::class.java,"shalu_just_us_chat.db").build().also{instance=it}
  }
 }
}
@Database(entities=[ChatMessageEntity::class],version=1,exportSchema=false)
abstract class WorkChatDatabase:RoomDatabase(){
 abstract fun chatMessageDao():ChatMessageDao
 companion object{
  @Volatile private var instance:WorkChatDatabase?=null
  fun get(context:Context):WorkChatDatabase=instance?: synchronized(this){
   instance?:Room.databaseBuilder(context.applicationContext,WorkChatDatabase::class.java,"shalu_work_chat.db").build().also{instance=it}
  }
 }
}
