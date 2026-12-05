package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.innertube.YouTube

/** The optional YouTube Music account. The cookie stays on the phone and signs the feed in. */
object AccountSettings {
    private var store: android.content.SharedPreferences? = null

    var cookie by mutableStateOf("")
        private set
    var visitorData by mutableStateOf("")
        private set
    var dataSyncId by mutableStateOf("")
        private set
    var name by mutableStateOf("")
        private set
    var email by mutableStateOf("")
        private set
    var avatarUrl by mutableStateOf("")
        private set

    val signedIn: Boolean get() = cookie.isNotBlank()

    fun init(context: Context) {
        if (store != null) return
        val p = context.applicationContext.getSharedPreferences("account", Context.MODE_PRIVATE)
        store = p
        cookie = p.getString("cookie", "").orEmpty()
        visitorData = p.getString("visitor_data", "").orEmpty()
        dataSyncId = p.getString("data_sync_id", "").orEmpty()
        name = p.getString("name", "").orEmpty()
        email = p.getString("email", "").orEmpty()
        avatarUrl = p.getString("avatar_url", "").orEmpty()
        apply()
    }

    private fun apply() {
        if (signedIn) {
            YouTube.cookie = cookie
            if (visitorData.isNotBlank()) YouTube.visitorData = visitorData
            if (dataSyncId.isNotBlank()) YouTube.dataSyncId = dataSyncId
            YouTube.useLoginForBrowse = true
        } else {
            YouTube.cookie = null
            YouTube.dataSyncId = null
            YouTube.useLoginForBrowse = false
        }
    }

    fun signIn(newCookie: String, newVisitorData: String, newDataSyncId: String) {
        cookie = newCookie
        if (newVisitorData.isNotBlank()) visitorData = newVisitorData
        if (newDataSyncId.isNotBlank()) dataSyncId = newDataSyncId
        apply()
        store?.edit()
            ?.putString("cookie", cookie)
            ?.putString("visitor_data", visitorData)
            ?.putString("data_sync_id", dataSyncId)
            ?.apply()
    }

    fun setProfile(newName: String, newEmail: String, newAvatarUrl: String) {
        name = newName
        email = newEmail
        avatarUrl = newAvatarUrl
        store?.edit()
            ?.putString("name", name)
            ?.putString("email", email)
            ?.putString("avatar_url", avatarUrl)
            ?.apply()
    }

    fun signOut() {
        cookie = ""; visitorData = ""; dataSyncId = ""
        name = ""; email = ""; avatarUrl = ""
        apply()
        store?.edit()?.clear()?.apply()
    }
}
