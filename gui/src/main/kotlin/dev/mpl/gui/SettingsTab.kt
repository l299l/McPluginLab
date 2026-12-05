package dev.mpl.gui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.mpl.api.BotFlag
import dev.mpl.api.BotSettings
import dev.mpl.api.ClientSettings
import dev.mpl.api.InstanceInfo
import dev.mpl.api.InstanceType
import dev.mpl.api.UpdateInstanceRequest
import kotlinx.coroutines.launch

@Composable
fun SettingsTab(state: AppState, info: InstanceInfo) {
    val def = info.def
    val id = def.id
    var memory by remember(def) { mutableStateOf(def.memory) }
    var jvmArgs by remember(def) { mutableStateOf(def.jvmArgs.joinToString(" ")) }
    var port by remember(def) { mutableStateOf(def.port?.toString().orEmpty()) }
    var group by remember(def) { mutableStateOf(def.group.orEmpty()) }
    var proxied by remember(def) { mutableStateOf(def.proxied) }
    var bots by remember(def) { mutableStateOf(def.bots) }
    var client by remember(def) { mutableStateOf(def.client) }
    val hasProxy = state.projectInstances.any { it.def.type.isProxy }
    val targets = state.projectInstances.map { it.def }.filter { it.isJoinTarget && it.id != id }.map { it.name }

    val request = UpdateInstanceRequest(
        proxied = proxied.takeIf { it != def.proxied },
        port = port.toIntOrNull()?.takeIf { it != def.port },
        memory = memory.trim().takeIf { it != def.memory },
        jvmArgs = jvmArgs.split(' ').filter(String::isNotBlank).takeIf { it != def.jvmArgs },
        group = group.trim().takeIf { it != def.group.orEmpty() },
        bots = bots?.let { it.copy(settings = it.settings.filterValues(String::isNotEmpty)) }?.takeIf { it != def.bots },
        client = client?.takeIf { it != def.client },
    )
    val changed = request != UpdateInstanceRequest()
    val valid = MEMORY.matches(memory.trim()) && group.length <= 32 && '/' !in group &&
        (def.port == null || port.toIntOrNull() in 1..65535) &&
        bots?.let { it.count in 1..500 && it.target.isNotBlank() } != false &&
        client?.let { USERNAME.matches(it.username) } != false
    val restartNeeded = info.state.isAlive && def.type != InstanceType.MARIADB

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (restartNeeded) "Changes apply when the instance restarts." else "Changes apply on the next start.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (changed) TextButton(onClick = {
                memory = def.memory; jvmArgs = def.jvmArgs.joinToString(" "); port = def.port?.toString().orEmpty()
                group = def.group.orEmpty(); proxied = def.proxied; bots = def.bots; client = def.client
            }) { Text("Discard") }
            Spacer(Modifier.size(8.dp))
            if (restartNeeded) OutlinedButton(onClick = { state.updateInstance(id, request) { state.action(id, "restart") } }, enabled = changed && valid && !state.isBusy(id)) {
                Text("Save and restart")
            }
            Spacer(Modifier.size(8.dp))
            Button(onClick = { state.updateInstance(id, request) }, enabled = changed && valid && !state.isBusy(id)) { Text("Save") }
        }

        SettingsCard("General") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(memory, { memory = it.trim() }, label = { Text("Memory") }, isError = !MEMORY.matches(memory), singleLine = true, modifier = Modifier.weight(1f))
                if (def.port != null) OutlinedTextField(port, { port = it.filter(Char::isDigit) }, label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            if (def.type != InstanceType.MARIADB) OutlinedTextField(jvmArgs, { jvmArgs = it }, label = { Text("JVM arguments") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            DropdownField("Group (type a new name to create one)", group, listOf(NO_GROUP) + state.groups, editable = true) { group = if (it == NO_GROUP) "" else it }
            if (def.type.isServer && hasProxy) CheckRow("Behind the project's proxy", proxied) { proxied = it }
        }

        client?.let { current ->
            SettingsCard("Minecraft client") {
                OutlinedTextField(
                    current.username, { client = current.copy(username = it.trim()) },
                    label = { Text("Player name") }, isError = !USERNAME.matches(current.username), singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                ChoiceField("Join on launch", current.target ?: NO_TARGET, listOf(NO_TARGET) + targets) { client = current.copy(target = it.takeIf { t -> t != NO_TARGET }) }
            }
        }

        bots?.let { current -> BotSettingsEditor(state, info, current, targets) { bots = it } }
    }
}

@Composable
private fun BotSettingsEditor(state: AppState, info: InstanceInfo, bots: BotSettings, targets: List<String>, onChange: (BotSettings) -> Unit) {
    var accounts by remember(info.def) { mutableStateOf(bots.accounts.joinToString("\n")) }

    SettingsCard("Bots") {
        ChoiceField("Connect to", bots.target, targets) { onChange(bots.copy(target = it)) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                bots.count.toString(), { value -> value.filter(Char::isDigit).toIntOrNull()?.let { onChange(bots.copy(count = it)) } },
                label = { Text("Bots") }, enabled = bots.accounts.isEmpty(), singleLine = true, modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                bots.prefix, { onChange(bots.copy(prefix = it.trim())) },
                label = { Text("Name prefix") }, enabled = bots.accounts.isEmpty(), singleLine = true, modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                bots.protocolVersion.orEmpty(), { onChange(bots.copy(protocolVersion = it.trim().ifEmpty { null })) },
                label = { Text("Protocol version") }, placeholder = { Text("follow target") }, singleLine = true, modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            accounts,
            { text ->
                accounts = text
                onChange(bots.copy(accounts = text.lines().map(String::trim).filter(String::isNotEmpty)))
            },
            label = { Text("Bot names, one per line (instead of prefix + count)") },
            minLines = 2, maxLines = 6, modifier = Modifier.fillMaxWidth(),
        )
        Text("Joins as: ${bots.accountNames.take(8).joinToString()}${if (bots.accountNames.size > 8) " …" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    BEHAVIOUR.forEach { (title, fields) ->
        SettingsCard(title) {
            fields.forEach { field -> SettingField(field.label, field.key, field.default, null, bots, onChange) }
        }
    }

    AllSettings(state, info, bots, onChange)
}

@Composable
private fun AllSettings(state: AppState, info: InstanceInfo, bots: BotSettings, onChange: (BotSettings) -> Unit) {
    var flags by remember(info.def.jar) { mutableStateOf<List<BotFlag>?>(null) }
    var loading by remember(info.def.jar) { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    var newKey by remember { mutableStateOf("") }
    var newValue by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    SettingsCard("All SoulFire settings") {
        val loaded = flags
        if (loaded == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (loading) "Asking SoulFire for its settings… the first time for a SoulFire version takes about a minute."
                    else "Every setting SoulFire ${info.def.version} offers (pathfinding, kill aura, proxies, forwarding bypass, …).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(enabled = !loading, onClick = {
                    loading = true
                    scope.launch {
                        runCatching { state.botFlags(info.def.id) }.onSuccess { flags = it }.onFailure(state::report)
                        loading = false
                    }
                }) { Text(if (loading) "Loading…" else "Show all settings") }
            }
        } else {
            OutlinedTextField(filter, { filter = it }, label = { Text("Search ${loaded.size} settings") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            val shown = loaded.filter { filter.isBlank() || it.name.contains(filter, true) || it.description.contains(filter, true) }
            shown.take(MAX_SHOWN).forEachIndexed { index, flag ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingField(flag.name, flag.name, flag.default, flag.description, bots, onChange, mono = true)
            }
            if (shown.size > MAX_SHOWN) Text("${shown.size - MAX_SHOWN} more, narrow the search", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        val unknown = bots.settings.keys.filter { key -> BEHAVIOUR.none { (_, fields) -> fields.any { it.key == key } } && flags?.none { it.name == key } != false }
        if (unknown.isNotEmpty()) {
            SectionLabel("Other settings", Modifier.padding(top = 8.dp))
            unknown.forEach { key ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(key, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(260.dp))
                    OutlinedTextField(bots.settings.getValue(key), { onChange(bots.copy(settings = bots.settings + (key to it))) }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onChange(bots.withSettings(mapOf(key to ""))) }) { Text("Remove") }
                }
            }
        }

        SectionLabel("Add a setting by name", Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(newKey, { newKey = it.trim().removePrefix("--") }, label = { Text("Name, e.g. kill-aura-enable") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(newValue, { newValue = it }, label = { Text("Value") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedButton(enabled = FLAG.matches(newKey) && newValue.isNotBlank(), onClick = {
                onChange(bots.withSettings(mapOf(newKey to newValue.trim())))
                newKey = ""
                newValue = ""
            }) { Text("Add") }
        }
    }
}

/** One SoulFire setting: a switch for booleans, a text field otherwise. Setting it back to the default removes the override. */
@Composable
private fun SettingField(label: String, key: String, default: String, description: String?, bots: BotSettings, onChange: (BotSettings) -> Unit, mono: Boolean = false) {
    val value = bots.settings[key] ?: default
    val overridden = key in bots.settings
    fun set(newValue: String) = onChange(bots.copy(settings = if (newValue == default) bots.settings - key else bots.settings + (key to newValue)))

    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = if (mono) FontFamily.Monospace else null,
                fontWeight = if (overridden) FontWeight.SemiBold else null,
            )
            description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (overridden) TextButton(onClick = { set(default) }) { Text("Reset") }
        if (default == "true" || default == "false") {
            Switch(value.toBoolean(), { set(it.toString()) }, modifier = Modifier.scale(0.8f))
        } else {
            OutlinedTextField(value, { set(it) }, singleLine = true, placeholder = { Text(default) }, modifier = Modifier.width(260.dp))
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    SectionLabel(title, Modifier.padding(start = 4.dp, top = 4.dp))
    Card { Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content) }
}

private class SfField(val key: String, val label: String, val default: String)

/** The SoulFire settings most tests need, with SoulFire's defaults. */
private val BEHAVIOUR = listOf(
    "Joining" to listOf(
        SfField("bot-join-delay-min", "Delay between joins, min (ms)", "1000"),
        SfField("bot-join-delay-max", "Delay between joins, max (ms)", "3000"),
        SfField("bot-concurrent-connects", "Bots connecting at once", "1"),
    ),
    "Reconnect and respawn" to listOf(
        SfField("auto-reconnect-enabled", "Reconnect when kicked or timed out", "true"),
        SfField("auto-reconnect-delay-min", "Reconnect delay, min (s)", "1"),
        SfField("auto-reconnect-delay-max", "Reconnect delay, max (s)", "5"),
        SfField("auto-respawn-enabled", "Respawn after death", "true"),
    ),
    "Login plugins (AuthMe and similar)" to listOf(
        SfField("auto-register-enabled", "Run /register and /login after joining", "false"),
        SfField("auto-register-password-format", "Password", "SoulFire"),
        SfField("auto-register-register-command", "Register command", "/register %password% %password%"),
        SfField("auto-register-login-command", "Login command", "/login %password%"),
    ),
    "Activity" to listOf(
        SfField("anti-afk-enabled", "Walk around (anti AFK)", "false"),
        SfField("auto-jump-enabled", "Jump at random intervals", "false"),
        SfField("auto-eat-enabled", "Eat when hungry", "false"),
        SfField("auto-armor-enabled", "Put on the best armor", "false"),
        SfField("auto-chat-message-enabled", "Send chat messages at random intervals", "false"),
        SfField("auto-chat-message-messages", "Chat messages, as [first, second, …]", "[Hello, Hi, Hey, How are you?]"),
        SfField("auto-chat-message-delay-min", "Chat delay, min (s)", "2"),
        SfField("auto-chat-message-delay-max", "Chat delay, max (s)", "5"),
    ),
    "Client" to listOf(
        SfField("client-brand-client-brand", "Client brand", "vanilla"),
        SfField("client-settings-client-locale", "Locale", "en_us"),
        SfField("client-settings-render-distance", "Render distance", "2"),
        SfField("chat-logger-enabled", "Log received chat in the console", "true"),
    ),
)

private const val MAX_SHOWN = 60
private val MEMORY = Regex("^[0-9]+[KkMmGg]$")
private val USERNAME = Regex("^[A-Za-z0-9_]{3,16}$")
private val FLAG = Regex("^[a-z0-9][a-z0-9-]*$")
