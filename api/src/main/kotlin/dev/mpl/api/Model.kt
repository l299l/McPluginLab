package dev.mpl.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class InstanceType(val software: String?, val role: Role) {
    @SerialName("paper") PAPER("paper", Role.SERVER),
    @SerialName("folia") FOLIA("folia", Role.SERVER),
    @SerialName("purpur") PURPUR("purpur", Role.SERVER),
    @SerialName("spigot") SPIGOT("spigot", Role.SERVER),
    @SerialName("velocity") VELOCITY("velocity", Role.PROXY),
    @SerialName("waterfall") WATERFALL("waterfall", Role.PROXY),
    @SerialName("bungeecord") BUNGEECORD("bungeecord", Role.PROXY),
    @SerialName("mariadb") MARIADB("mariadb", Role.DATABASE),
    @SerialName("soulfire") SOULFIRE("soulfire", Role.BOTS),
    @SerialName("client") CLIENT("minecraft", Role.CLIENT),
    @SerialName("custom") CUSTOM(null, Role.OTHER);

    enum class Role { SERVER, PROXY, DATABASE, BOTS, CLIENT, OTHER }

    val isServer: Boolean get() = role == Role.SERVER
    val isProxy: Boolean get() = role == Role.PROXY
    val isDatabase: Boolean get() = role == Role.DATABASE
    val isPaperBased: Boolean get() = this == PAPER || this == FOLIA || this == PURPUR
    val isPlayer: Boolean get() = role == Role.BOTS || role == Role.CLIENT

    val defaultStopCommand: String
        get() = when (role) {
            Role.PROXY -> "end"
            Role.DATABASE, Role.BOTS, Role.CLIENT -> ""
            else -> "stop"
        }

    val defaultReadyPattern: String
        get() = when (this) {
            WATERFALL, BUNGEECORD -> """Listening on /"""
            MARIADB -> """ready for connections"""
            SOULFIRE -> """Loaded \d+ accounts"""
            CLIENT -> """Setting user: """
            else -> """Done \([0-9.,]+s\)!"""
        }
}

@Serializable
data class InstanceId(val project: String, val name: String) {
    override fun toString() = "$project/$name"

    companion object {
        fun parse(value: String, defaultProject: String): InstanceId {
            val project = value.substringBefore('/', defaultProject)
            return InstanceId(project, value.substringAfter('/'))
        }
    }
}

@Serializable
data class ProjectDef(
    val name: String,
    val dir: String,
    val onlineMode: Boolean = false,
    val forwardingSecret: String = "",
    val plugins: List<PluginLink> = emptyList(),
    val groups: List<String> = emptyList(),
)

@Serializable
data class PluginLink(
    val name: String,
    val source: String,
    val targets: List<String> = emptyList(),
    val autoDeploy: Boolean = true,
    val restart: Boolean = true,
    val db: DbBinding? = null,
)

/**
 * Writes the project database's connection details into a plugin's config file on every network sync.
 * [values] maps a config key (YAML path like `storage.host`, or a properties/TOML key) to a template using
 * `{host}`, `{port}`, `{database}`, `{user}`, `{password}` and `{jdbc}`. [file] is relative to the server folder.
 */
@Serializable
data class DbBinding(
    val file: String,
    val values: Map<String, String> = emptyMap(),
)

@Serializable
data class DatabaseSettings(
    val database: String,
    val user: String = "mpl",
    val password: String,
    val bindAll: Boolean = false,
) {
    fun jdbc(host: String, port: Int) = "jdbc:mariadb://$host:$port/$database"
}

@Serializable
data class DatabaseInfo(
    val host: String,
    val port: Int,
    val database: String,
    val user: String,
    val password: String,
    val jdbc: String,
    val bindAll: Boolean = false,
)

@Serializable data class SqlRequest(val sql: String, val asRoot: Boolean = false)
@Serializable data class SqlResult(val output: String)

@Serializable
data class PluginStatus(
    val link: PluginLink,
    val jar: String? = null,
    val deployedJar: String? = null,
    val deployedAt: Long? = null,
    val error: String? = null,
)

@Serializable
data class UpdateProjectRequest(val onlineMode: Boolean? = null, val dir: String? = null)

@Serializable
data class UpdateInstanceRequest(
    val proxied: Boolean? = null,
    val port: Int? = null,
    val memory: String? = null,
    val jvmArgs: List<String>? = null,
    /** Folder in the project; an empty string removes the instance from its group. */
    val group: String? = null,
    val bots: BotSettings? = null,
    val client: ClientSettings? = null,
)

@Serializable
data class GroupRequest(val instances: List<String> = emptyList(), val wait: Boolean = false, val group: String? = null)

@Serializable
data class InstanceGroupRequest(val name: String, val index: Int? = null)

@Serializable
data class BotFlag(val name: String, val description: String = "", val default: String = "", val type: String = "")

@Serializable
data class FileEntry(val path: String, val directory: Boolean, val size: Long)

@Serializable
data class FileContent(val path: String, val text: String)

@Serializable
data class ProjectInfo(
    val def: ProjectDef,
    val instances: Int,
    val running: Int,
)

@Serializable
data class CreateProjectRequest(val name: String, val dir: String? = null)

@Serializable
data class InstanceDef(
    val project: String,
    val name: String,
    val type: InstanceType,
    val version: String = "",
    val build: Int? = null,
    val dir: String,
    val jar: String = "server.jar",
    val java: String = AUTO_JAVA,
    val javaVersion: Int? = null,
    val memory: String = "2G",
    val jvmArgs: List<String> = emptyList(),
    val args: List<String> = emptyList(),
    val port: Int? = null,
    val stopCommand: String? = null,
    val readyPattern: String? = null,
    val env: Map<String, String> = emptyMap(),
    val bots: BotSettings? = null,
    val client: ClientSettings? = null,
    val proxied: Boolean = true,
    val database: DatabaseSettings? = null,
    val group: String? = null,
) {
    val id: InstanceId get() = InstanceId(project, name)
    val effectiveStopCommand: String get() = stopCommand ?: type.defaultStopCommand
    val effectiveReadyPattern: String get() = readyPattern ?: type.defaultReadyPattern

    companion object {
        const val AUTO_JAVA = "auto"
    }
}

@Serializable
data class ClientSettings(
    val username: String,
    val target: String? = null,
)

@Serializable
data class BotSettings(
    val target: String,
    val count: Int = 1,
    val prefix: String = "Bot",
    val accounts: List<String> = emptyList(),
    val protocolVersion: String? = null,
    /** Extra SoulFire settings as CLI flag names without the leading dashes, e.g. `auto-reconnect-enabled` to `true`. */
    val settings: Map<String, String> = emptyMap(),
) {
    val accountNames: List<String> get() = accounts.ifEmpty { (1..count).map { "$prefix$it" } }

    /** Adds or replaces settings; an empty value removes the setting. */
    fun withSettings(changes: Map<String, String>) = copy(settings = (settings + changes).filterValues { it.isNotEmpty() })

    companion object {
        /** Parses `key=value` entries (a leading `--` on the key is allowed). */
        fun parseSettings(entries: List<String>): Map<String, String> = entries.filter { it.isNotBlank() }.associate { entry ->
            require('=' in entry) { "Expected key=value, got '$entry'" }
            entry.substringBefore('=').trim().removePrefix("--") to entry.substringAfter('=').trim()
        }
    }
}

@Serializable
enum class InstanceState { STOPPED, STARTING, RUNNING, STOPPING, CRASHED }

@Serializable
data class InstanceInfo(
    val def: InstanceDef,
    val state: InstanceState,
    val pid: Long? = null,
    val exitCode: Int? = null,
    val nextLogSeq: Long = 0,
)

@Serializable
data class CreateInstanceRequest(
    val project: String,
    val name: String,
    val type: InstanceType,
    val version: String? = null,
    val build: Int? = null,
    val dir: String? = null,
    val port: Int? = null,
    val memory: String? = null,
    val java: String? = null,
    val jar: String? = null,
    val acceptEula: Boolean = true,
    val offlineMode: Boolean = false,
    val bots: BotSettings? = null,
    val client: ClientSettings? = null,
    val proxied: Boolean = false,
    val databaseName: String? = null,
    val bindAll: Boolean = false,
    val group: String? = null,
)

@Serializable data class CommandRequest(val command: String)
@Serializable data class LogLine(val seq: Long, val text: String)
@Serializable data class LogPage(val lines: List<LogLine>, val next: Long)
@Serializable data class WaitResult(val matched: Boolean, val line: LogLine? = null, val next: Long)
@Serializable data class VersionList(val project: String, val versions: List<String>)
@Serializable data class ApiError(val error: String)
@Serializable data class Ok(val ok: Boolean = true, val message: String? = null)

@Serializable
data class DaemonInfo(val port: Int, val token: String, val pid: Long, val version: String, val build: String = "")

@Serializable
data class TerminalSize(val cols: Int, val rows: Int)

@Serializable
sealed interface Event {
    @Serializable @SerialName("state")
    data class StateChanged(val id: InstanceId, val state: InstanceState, val exitCode: Int? = null) : Event

    @Serializable @SerialName("instances")
    data class InstancesChanged(val project: String) : Event

    @Serializable @SerialName("projects")
    data object ProjectsChanged : Event

    @Serializable @SerialName("plugins")
    data class PluginsChanged(val project: String) : Event
}
