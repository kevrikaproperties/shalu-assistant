package com.shalu.assistant.modules

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

/**
 * Resolves spoken contact names from the live address book. It only opens ACTION_DIAL;
 * the user must review the number and tap Call in Android's dialler.
 */
object VoiceDialer {
    fun handle(activity: android.app.Activity, spoken: String): Boolean {
        val match = Regex("^(?:call|dial|phone|அழை|கால் பண்ணு)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(spoken.trim()) ?: return false
        val contactName = match.groupValues[1].trim()
        if (contactName.isBlank()) return false
        if (ContextCompat.checkSelfPermission(activity, android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(arrayOf(android.Manifest.permission.READ_CONTACTS), 9301)
            android.widget.Toast.makeText(activity, "Allow Contacts permission, then repeat the call command.", android.widget.Toast.LENGTH_LONG).show()
            return true
        }
        val matches = mutableListOf<Pair<String, String>>()
        val uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(contactName))
        runCatching {
            activity.contentResolver.query(
                uri,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIndex).orEmpty()
                    val number = cursor.getString(numberIndex).orEmpty()
                    if (name.isNotBlank() && number.isNotBlank() && matches.none { it.second == number }) matches += name to number
                }
            }
        }.onFailure {
            android.widget.Toast.makeText(activity, "Could not search contacts: ${it.localizedMessage}", android.widget.Toast.LENGTH_LONG).show()
            return true
        }
        when (matches.size) {
            0 -> android.widget.Toast.makeText(activity, "No matching contact found for $contactName.", android.widget.Toast.LENGTH_LONG).show()
            1 -> openDialler(activity, matches.first().second)
            else -> AlertDialog.Builder(activity)
                .setTitle("Which contact should I dial?")
                .setItems(matches.map { "${it.first} • ${it.second}" }.toTypedArray()) { _, index ->
                    openDialler(activity, matches[index].second)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        return true
    }

    private fun openDialler(context: Context, number: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))) }
            .onFailure { android.widget.Toast.makeText(context, "Could not open the phone dialler.", android.widget.Toast.LENGTH_LONG).show() }
    }
}
