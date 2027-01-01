package com.shalu.assistant.modules
import android.content.Context
object ShaluModulePrefs {
 private const val FILE="shalu_modules"
 private fun prefs(c:Context)=c.getSharedPreferences(FILE,Context.MODE_PRIVATE)
 fun enabled(c:Context,key:String,default:Boolean=false)=prefs(c).getBoolean(key,default)
 fun setEnabled(c:Context,key:String,value:Boolean){prefs(c).edit().putBoolean(key,value).apply()}
 fun string(c:Context,key:String,default:String)=prefs(c).getString(key,default)?:default
 fun setString(c:Context,key:String,value:String){prefs(c).edit().putString(key,value).apply()}
 fun blockedPackages(c:Context)=prefs(c).getStringSet("blocked_notification_packages",emptySet())?.toSet()?:emptySet()
 fun setBlockedPackages(c:Context,value:Set<String>){prefs(c).edit().putStringSet("blocked_notification_packages",value).apply()}
}