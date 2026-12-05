package dev.mpl.core

import dev.mpl.api.BotSettings
import dev.mpl.api.InstanceDef
import dev.mpl.api.InstanceType
import dev.mpl.core.bots.SoulFire
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SoulFireTest {
    @Test
    fun parsesGeneratedFlagTable() {
        val flags = SoulFire.parseFlags(
            listOf(
                "[14:20:20] [main/INFO]: | `-s`, `--start` | `false` | Whether to start the session automatically |",
                "[14:20:20] [main/INFO]: | `--bot-address` | `127.0.0.1:25565` | Address to connect to |",
                "[14:20:20] [main/INFO]: | `--bot-join-delay-min` | `1000` | Minimum delay between joins in milliseconds |",
                "[14:20:20] [main/INFO]: | `--auto-reconnect-enabled` | `true` | Reconnect a bot when it times out/is kicked |",
                "[14:20:20] [main/INFO]: | `--auto-chat-message-messages` | `[Hello, Hi]` | List of chat messages to send |",
                "[14:20:20] [main/INFO]: | `--ai-api-key` | `` | API key or none if using a custom provider |",
                "[14:20:20] [main/INFO]: | `--bot-protocol-version` | `RELEASE\\|777` | Minecraft protocol version to use |",
                "[14:20:20] [main/INFO]: Shutting down...",
            ),
        )
        assertEquals(listOf("bot-join-delay-min", "auto-reconnect-enabled", "auto-chat-message-messages", "ai-api-key"), flags.map { it.name })
        assertEquals(listOf("number", "boolean", "list", "text"), flags.map { it.type })
        assertEquals("Reconnect a bot when it times out/is kicked", flags[1].description)
        assertEquals("", flags[3].default)
    }

    @Test
    fun passesSettingsAsFlags() {
        val dir = Files.createTempDirectory("mpl-bots")
        val cache = Files.createTempDirectory("mpl-cache")
        val def = InstanceDef(project = "p", name = "bots", type = InstanceType.SOULFIRE, dir = dir.toString(), jar = "SoulFireCLI.jar")
        val settings = BotSettings("lobby", count = 2, settings = mapOf("auto-reconnect-enabled" to "false", "bot-join-delay-min" to "50", "auto-chat-message-messages" to "[Hi there, Yo]"))
        val command = SoulFire(cache.resolve("jars"), cache.resolve("soulfire")).command(def, "java", settings, "127.0.0.1:30001", "1.21.4")
        assertTrue("--auto-reconnect-enabled=false" in command)
        assertTrue("--bot-join-delay-min=50" in command)
        assertEquals(listOf("--auto-chat-message-messages=Hi there", "--auto-chat-message-messages=Yo"), command.filter { it.startsWith("--auto-chat") })
        assertTrue(command.indexOf("--account-type=OFFLINE") < command.indexOf("--auto-reconnect-enabled=false"))
        assertEquals(listOf("Bot1", "Bot2"), Files.readAllLines(dir.resolve("accounts.txt")))
    }

    @Test
    fun mergesAndRemovesSettings() {
        val bots = BotSettings("lobby", settings = mapOf("a" to "1", "b" to "2"))
        val merged = bots.withSettings(BotSettings.parseSettings(listOf("--a=3", "b=", "c = x=y")))
        assertEquals(mapOf("a" to "3", "c" to "x=y"), merged.settings)
        assertFalse("b" in merged.settings)
    }
}
