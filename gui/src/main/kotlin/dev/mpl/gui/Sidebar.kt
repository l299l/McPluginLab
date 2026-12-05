package dev.mpl.gui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.mpl.api.InstanceInfo
import dev.mpl.api.InstanceState
import dev.mpl.api.InstanceType

@Composable
fun Sidebar(state: AppState, onCreate: (group: String?) -> Unit, modifier: Modifier = Modifier) {
    val project = state.project ?: return
    val groups = project.def.groups
    val ungrouped = state.projectInstances.filter { it.def.group !in groups }
    val proxies = ungrouped.filter { it.def.type.isProxy }
    val bots = ungrouped.filter { it.def.type == InstanceType.SOULFIRE }
    val clients = ungrouped.filter { it.def.type == InstanceType.CLIENT }
    val databases = ungrouped.filter { it.def.type.isDatabase }
    val servers = ungrouped - (proxies + databases + bots + clients).toSet()
    var naming by remember { mutableStateOf<GroupNaming?>(null) }

    Column(modifier.background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
        TextButton(onClick = { state.openProject = null }) { Text("← Projects") }
        Text(project.def.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp))
        Text(
            project.def.dir.shortPath,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp).clickable { state.openFolder(project.def.dir) },
        )
        Spacer(Modifier.size(8.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val running = state.projectInstances.count { it.state == InstanceState.RUNNING }
            val proxy = state.projectInstances.firstOrNull { it.def.type.isProxy }
            item { NavRow("Overview", "$running of ${state.projectInstances.size} running", state.page == AppState.ProjectPage.OVERVIEW) { state.page = AppState.ProjectPage.OVERVIEW } }
            item { NavRow("Plugins", "${state.plugins.size} linked", state.page == AppState.ProjectPage.PLUGINS) { state.page = AppState.ProjectPage.PLUGINS } }
            item { NavRow("Network", proxy?.def?.type?.name?.lowercase() ?: "no proxy", state.page == AppState.ProjectPage.NETWORK) { state.page = AppState.ProjectPage.NETWORK } }
            groups.forEachIndexed { index, group ->
                groupSection(state, group, index, groups.size, onCreate, onRename = { naming = GroupNaming(group) })
            }
            section("Proxies", proxies, state, onNewGroup = { naming = GroupNaming(null, it) })
            section("Databases", databases, state, onNewGroup = { naming = GroupNaming(null, it) })
            section("Servers", servers, state, onNewGroup = { naming = GroupNaming(null, it) })
            section("Bots", bots, state, onNewGroup = { naming = GroupNaming(null, it) })
            section("Clients", clients, state, onNewGroup = { naming = GroupNaming(null, it) })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onCreate(null) }, modifier = Modifier.weight(1f)) { Text("Add instance") }
            OutlinedButton(onClick = { naming = GroupNaming(null) }, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("+ Group") }
        }
    }

    naming?.let { request ->
        val close = { naming = null }
        if (request.group == null) NameDialog("New group", "Group name", confirm = "Create", onClose = close) { name ->
            val member = request.member
            if (member == null) state.createGroup(name, onDone = close)
            else {
                state.setGroup(member, name)
                close()
            }
        } else NameDialog("Rename group", "Group name", initial = request.group, confirm = "Rename", onClose = close) { name ->
            state.renameGroup(request.group, name, onDone = close)
        }
    }
}

private class GroupNaming(val group: String?, val member: dev.mpl.api.InstanceId? = null)

private fun LazyListScope.groupSection(
    state: AppState,
    group: String,
    index: Int,
    count: Int,
    onCreate: (String?) -> Unit,
    onRename: () -> Unit,
) {
    val members = state.projectInstances.filter { it.def.group == group }.sortedWith(compareBy({ ROLE_ORDER.indexOf(it.def.type.role) }, { it.def.name }))
    val collapsed = state.isCollapsed(group)
    item(key = "group:$group") {
        GroupHeader(state, group, members, collapsed) {
            MenuItem("Start group") { state.groupAction(group, "start") }
            MenuItem("Stop group") { state.groupAction(group, "stop") }
            MenuItem("Restart group") { state.groupAction(group, "restart") }
            HorizontalDivider()
            MenuItem("Add instance here") { onCreate(group) }
            MenuItem("Rename…", onClick = onRename)
            if (index > 0) MenuItem("Move up") { state.moveGroup(group, index - 1) }
            if (index < count - 1) MenuItem("Move down") { state.moveGroup(group, index + 1) }
            MenuItem("Delete group (keeps instances)") { state.removeGroup(group) }
        }
    }
    if (!collapsed) {
        if (members.isEmpty()) item(key = "group-empty:$group") {
            Text(
                "Empty. Right-click an instance to move it here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 28.dp, top = 2.dp, bottom = 6.dp),
            )
        }
        items(members, key = { it.def.id.toString() }) { info ->
            InstanceRow(state, info, indent = true, onNewGroup = {})
        }
    }
}

private fun LazyListScope.section(title: String, rows: List<InstanceInfo>, state: AppState, onNewGroup: (dev.mpl.api.InstanceId) -> Unit) {
    if (rows.isEmpty()) return
    item { SectionLabel(title, Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)) }
    items(rows, key = { it.def.id.toString() }) { info -> InstanceRow(state, info, indent = false, onNewGroup = { onNewGroup(info.def.id) }) }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GroupHeader(state: AppState, group: String, members: List<InstanceInfo>, collapsed: Boolean, menu: @Composable MenuScope.() -> Unit) {
    var open by remember { mutableStateOf(false) }
    val running = members.count { it.state == InstanceState.RUNNING }
    Box {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(8.dp))
                .onPointerEvent(PointerEventType.Press) { if (it.buttons.isSecondaryPressed) open = true }
                .clickable { state.toggleGroup(group) }
                .padding(start = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (collapsed) "▸" else "▾", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(16.dp))
            Text(group, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("$running/${members.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val busy = state.isBusy("group:${state.openProject}:$group")
            if (members.isNotEmpty()) TextButton(
                onClick = { state.groupAction(group, if (running > 0) "stop" else "start") },
                enabled = !busy,
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) { Text(if (running > 0) "■" else "▶") }
            TextButton(onClick = { open = true }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("⋯") }
        }
        ContextMenu(open, onClose = { open = false }, content = menu)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun InstanceRow(state: AppState, info: InstanceInfo, indent: Boolean, onNewGroup: () -> Unit) {
    val id = info.def.id
    val selected = state.page == AppState.ProjectPage.INSTANCE && id == state.selected
    val background = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().padding(start = if (indent) 16.dp else 0.dp).clip(RoundedCornerShape(8.dp)).background(background)
                .onPointerEvent(PointerEventType.Press) { if (it.buttons.isSecondaryPressed) open = true }
                .clickable { state.select(id) }
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StateDot(info.state)
            Spacer(Modifier.size(10.dp))
            Column {
                Text(info.def.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(info.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        ContextMenu(open, onClose = { open = false }) {
            if (info.state.isAlive) {
                MenuItem("Restart") { state.action(id, "restart") }
                MenuItem("Stop") { state.action(id, "stop") }
            } else MenuItem("Start") { state.action(id, "start") }
            HorizontalDivider()
            state.groups.filter { it != info.def.group }.forEach { group -> MenuItem("Move to $group") { state.setGroup(id, group) } }
            if (info.def.group != null && info.def.group in state.groups) MenuItem("Remove from ${info.def.group}") { state.setGroup(id, null) }
            if (!indent) MenuItem("New group with this instance…", onClick = onNewGroup)
        }
    }
}

@Composable
private fun NavRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val background = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(background).clickable(onClick = onClick).padding(10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

class MenuScope(val close: () -> Unit)

@Composable
fun MenuScope.MenuItem(label: String, onClick: () -> Unit) =
    DropdownMenuItem(text = { Text(label, style = MaterialTheme.typography.bodyMedium) }, onClick = { close(); onClick() })

/** A popup menu; the console (a Swing component drawn above Compose) is hidden while it is open, like for dialogs. */
@Composable
fun ContextMenu(open: Boolean, onClose: () -> Unit, content: @Composable MenuScope.() -> Unit) {
    if (open) DisposableEffect(Unit) {
        openDialogs.intValue++
        onDispose { openDialogs.intValue-- }
    }
    DropdownMenu(open, onDismissRequest = onClose) { MenuScope(onClose).content() }
}

private val ROLE_ORDER = listOf(InstanceType.Role.PROXY, InstanceType.Role.DATABASE, InstanceType.Role.SERVER, InstanceType.Role.OTHER, InstanceType.Role.BOTS, InstanceType.Role.CLIENT)
