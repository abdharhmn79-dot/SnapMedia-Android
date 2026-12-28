package com.snapmedia.app.ui.browser

import android.content.Context
import android.webkit.CookieManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.snapmedia.app.R
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val Context.historyStore by preferencesDataStore("browse_history")
private val HISTORY = stringPreferencesKey("entries")

data class Visit(val title: String, val url: String, val time: Long)

private fun decode(raw: String?): List<Visit> = runCatching {
    val array = JSONArray(raw ?: "[]")
    List(array.length()) {
        val o = array.getJSONObject(it)
        Visit(o.getString("t"), o.getString("u"), o.getLong("w"))
    }
}.getOrDefault(emptyList())

private suspend fun updateHistory(context: Context, change: (List<Visit>) -> List<Visit>) {
    context.applicationContext.historyStore.edit { prefs ->
        val array = JSONArray()
        change(decode(prefs[HISTORY])).take(500).forEach {
            array.put(JSONObject().put("t", it.title).put("u", it.url).put("w", it.time))
        }
        prefs[HISTORY] = array.toString()
    }
}

/** Newest first; a repeat of the latest URL only refreshes its title and time. */
suspend fun recordVisit(context: Context, title: String?, url: String) {
    if (!url.startsWith("http")) return
    updateHistory(context) { list ->
        val last = list.firstOrNull()?.takeIf { it.url == url }
        val name = title?.takeIf { it.isNotBlank() } ?: last?.title ?: url
        listOf(Visit(name, url, System.currentTimeMillis())) + if (last != null) list.drop(1) else list
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySheet(onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val flow = remember { context.applicationContext.historyStore.data.map { decode(it[HISTORY]) } }
    val all by flow.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    val shown = all.filter { it.title.contains(query, true) || it.url.contains(query, true) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.history_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        TextButton(onClick = { scope.launch { updateHistory(context) { emptyList() } } }) {
            Text(stringResource(R.string.history_clear))
        }
        LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
            items(shown) { visit ->
                ListItem(
                    headlineContent = { Text(visit.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        val time = java.text.DateFormat.getDateTimeInstance(3, 3).format(java.util.Date(visit.time))
                        Text(time + "\n" + visit.url, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    },
                    trailingContent = {
                        IconButton(onClick = { scope.launch { updateHistory(context) { it - visit } } }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.history_delete))
                        }
                    },
                    modifier = Modifier.clickable { onDismiss(); onOpen(visit.url) }
                )
            }
        }
    }
}

private class Platform(val name: String, val domains: List<String>, val loginCookies: List<String>)

private val platforms = listOf(
    Platform("Google / YouTube", listOf("google.com", "accounts.google.com", "youtube.com"), listOf("SID", "SAPISID", "LOGIN_INFO")),
    Platform("Facebook", listOf("facebook.com"), listOf("c_user")),
    Platform("Instagram", listOf("instagram.com"), listOf("sessionid")),
    Platform("TikTok", listOf("tiktok.com"), listOf("sessionid")),
    Platform("X", listOf("x.com", "twitter.com"), listOf("auth_token"))
)

private fun cookieNames(domain: String): List<String> {
    val manager = CookieManager.getInstance()
    return listOf("https://$domain", "https://www.$domain")
        .flatMap { manager.getCookie(it)?.split(";").orEmpty() }
        .map { it.substringBefore('=').trim() }.distinct()
}

/** CookieManager cannot delete by site, so each cookie is expired by name. */
private fun signOut(platform: Platform) {
    val manager = CookieManager.getInstance()
    platform.domains.forEach { domain ->
        cookieNames(domain).forEach { name ->
            val gone = "$name=; Max-Age=0; Path=/; Secure"
            manager.setCookie("https://$domain", gone)
            manager.setCookie("https://www.$domain", gone)
            manager.setCookie("https://$domain", "$gone; Domain=.$domain")
        }
    }
    manager.flush()
}

@Composable
fun SessionsDialog(onChanged: () -> Unit, onDismiss: () -> Unit) {
    var version by remember { mutableStateOf(0) }
    val signedIn = remember(version) {
        platforms.filter { p -> p.domains.any { d -> cookieNames(d).any { it in p.loginCookies } } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sessions_title)) },
        text = {
            Column {
                if (signedIn.isEmpty()) Text(stringResource(R.string.sessions_none))
                signedIn.forEach { platform ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(platform.name, modifier = Modifier.weight(1f))
                        TextButton(onClick = { signOut(platform); version++; onChanged() }) {
                            Text(stringResource(R.string.sessions_sign_out))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.br_exit_close)) } },
        dismissButton = {
            TextButton(onClick = {
                CookieManager.getInstance().removeAllCookies {
                    CookieManager.getInstance().flush()
                    version++
                    onChanged()
                }
            }) { Text(stringResource(R.string.sessions_clear_all)) }
        }
    )
}
