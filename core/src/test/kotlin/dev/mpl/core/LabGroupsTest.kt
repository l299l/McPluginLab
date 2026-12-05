package dev.mpl.core

import dev.mpl.api.BotSettings
import dev.mpl.api.ClientSettings
import dev.mpl.api.CreateInstanceRequest
import dev.mpl.api.CreateProjectRequest
import dev.mpl.api.InstanceId
import dev.mpl.api.InstanceType
import dev.mpl.api.UpdateInstanceRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LabGroupsTest {
    private val home: Path = Files.createTempDirectory("mpl-home")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lab = Lab(Workspace(home, home.resolve("cache")), scope)

    @AfterTest
    fun close() = scope.cancel()

    private suspend fun server(name: String, port: Int, group: String? = null, proxied: Boolean = false) {
        val dir = home.resolve("servers/p/$name").createDirectories()
        dir.resolve("server.jar").writeText("")
        lab.create(CreateInstanceRequest("p", name, InstanceType.PAPER, version = "1.21.4", dir = dir.toString(), jar = "server.jar", port = port, group = group, proxied = proxied))
    }

    private suspend fun bots(name: String, target: String) {
        val dir = home.resolve("servers/p/$name").createDirectories()
        dir.resolve("SoulFireCLI-2.10.9.jar").writeText("")
        lab.create(CreateInstanceRequest("p", name, InstanceType.SOULFIRE, dir = dir.toString(), jar = "SoulFireCLI-2.10.9.jar", bots = BotSettings(target)))
    }

    private fun groups() = lab.projects().single { it.def.name == "p" }.def.groups

    @Test
    fun serversAreStandaloneByDefault(): Unit = runBlocking {
        lab.createProject(CreateProjectRequest("p"))
        server("lobby", 30001)
        assertFalse(lab.info(InstanceId("p", "lobby")).def.proxied)
    }

    @Test
    fun groupsFollowRenameAndRemove(): Unit = runBlocking {
        lab.createProject(CreateProjectRequest("p"))
        server("lobby", 30001, group = "hub")
        server("game1", 30002, group = "games")
        server("game2", 30003)
        lab.updateInstance(InstanceId("p", "game2"), UpdateInstanceRequest(group = "games"))
        assertEquals(listOf("hub", "games"), groups())
        assertEquals(listOf("game1", "game2"), lab.groupMembers("p", "games").sorted())

        lab.updateGroup("p", "games", "arena", index = 0)
        assertEquals(listOf("arena", "hub"), groups())
        assertEquals("arena", lab.info(InstanceId("p", "game1")).def.group)

        lab.removeGroup("p", "arena")
        assertEquals(listOf("hub"), groups())
        assertNull(lab.info(InstanceId("p", "game1")).def.group)

        lab.updateInstance(InstanceId("p", "lobby"), UpdateInstanceRequest(group = ""))
        assertNull(lab.info(InstanceId("p", "lobby")).def.group)
        assertTrue(lab.groupMembers("p", "hub").isEmpty())
        assertFailsWith<IllegalArgumentException> { lab.createGroup("p", "hub") }
        assertFailsWith<IllegalArgumentException> { lab.createGroup("p", "a/b") }
    }

    @Test
    fun groupsSurviveRestart(): Unit = runBlocking {
        lab.createProject(CreateProjectRequest("p"))
        server("lobby", 30001, group = "hub")
        lab.createGroup("p", "empty")
        lab = Lab(Workspace(home, home.resolve("cache")), scope)
        assertEquals(listOf("hub", "empty"), groups())
        assertEquals("hub", lab.info(InstanceId("p", "lobby")).def.group)
    }

    @Test
    fun botTargetCanBeChanged(): Unit = runBlocking {
        lab.createProject(CreateProjectRequest("p"))
        server("lobby", 30001)
        server("game1", 30002)
        bots("bots", "lobby")
        val id = InstanceId("p", "bots")
        val changed = lab.updateInstance(id, UpdateInstanceRequest(bots = BotSettings("game1", count = 3, settings = mapOf("auto-jump-enabled" to "true"))))
        assertEquals("game1", changed.def.bots?.target)
        assertEquals(3, changed.def.bots?.count)

        assertFailsWith<IllegalArgumentException> { lab.updateInstance(id, UpdateInstanceRequest(bots = BotSettings("nope"))) }
        assertFailsWith<IllegalArgumentException> { lab.updateInstance(id, UpdateInstanceRequest(bots = BotSettings("lobby", settings = mapOf("bot-address" to "x")))) }
        assertFailsWith<IllegalArgumentException> { lab.updateInstance(id, UpdateInstanceRequest(client = ClientSettings("Steve"))) }
        assertEquals("game1", lab.info(id).def.bots?.target)
    }

    @Test
    fun oldInstanceFilesStayProxied() {
        val file = home.resolve("projects/old/instances").createDirectories().resolve("lobby.yaml")
        home.resolve("projects/old/project.yaml").writeText("name: old\ndir: ${home.resolve("servers/old")}\n")
        file.writeText("project: old\nname: lobby\ntype: paper\ndir: ${home.resolve("servers/old/lobby")}\n")
        lab = Lab(Workspace(home, home.resolve("cache")), scope)
        val def = lab.info(InstanceId("old", "lobby")).def
        assertTrue(def.proxied)
        assertNull(def.group)
        assertTrue(home.resolve("projects/old/project.yaml").readText().contains("forwardingSecret"))
    }
}
