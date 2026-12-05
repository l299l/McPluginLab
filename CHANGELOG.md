# Changelog

All notable changes to McPluginLab are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow
[Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added

- **Instance groups.** Folders inside a project, for example *hub*, *games* or *test bots*.
  - GUI: **+ Group** in the sidebar. Right-click an instance to move it into a group. Group headers collapse and have
    start/stop plus a menu to rename, reorder or delete the group. The Overview page shows one card per group, each
    with its own start, stop and restart. The New instance dialog has a Group field.
  - CLI: `mpl group ls|create|rename|rm -P <project>`, `mpl create -g`, `mpl set -g`, `mpl up|down -g <group>`.
  - Deleting a group keeps its instances.
- **Settings tab** on every instance: memory, port, JVM arguments, group and behind-proxy.
- **Change where bots and clients join.** The target, bot count, names and protocol version of SoulFire bots and the
  player name and target of the Minecraft client can be changed after creation, on the Settings tab or with
  `mpl set --target/--count/--prefix/--accounts/--protocol/--username`. Changes apply on the next start.
- **SoulFire settings.** Every SoulFire setting can be set per bot instance:
  - The Settings tab has a form for the common ones: join delay, reconnect, respawn, `/register` and `/login`,
    anti-AFK, jumping, eating, armor, chat messages and client brand.
  - **Show all settings** lists all of them with their defaults and descriptions, read from the SoulFire jar.
  - CLI: `mpl create|set --sf key=value` and `mpl bot-flags`.
- **More MCP tools:**
  - projects: `create_project`, `update_project`, `remove_project`
  - instances: `update_instance`, `remove_instance`
  - groups: `create_group`, `rename_group`, `remove_group`
  - plugins: `link_plugin`, `unlink_plugin`
  - other: `list_versions`, `list_bot_flags`, `restart_project`
  - `create_instance` also takes `memory`, `proxied`, `group`, `bot_accounts`, `protocol` and `bot_settings`.
  - `start_project` and `stop_project` take a `group`.

### Changed

- **New servers are standalone by default.** The New instance dialog leaves *Behind the project's proxy* unchecked,
  `mpl create` takes `--proxied` instead of `--standalone`, and MCP `create_instance` has `proxied` (default false).
  Existing servers keep their setting.
- Bots and clients can only target servers and proxies (not databases or other bots).

### Fixed

- **Deploying a plugin no longer deletes other plugins with a similar file name.** A link such as `MyPlugin-*.jar`
  used to remove every jar in `plugins/` matching that pattern, for example a hand-copied `MyPlugin-Addon-1.0.jar`.
  Now only older versions of the same plugin (same name in `plugin.yml`, `paper-plugin.yml`, `velocity-plugin.json`
  or `bungee.yml`) and the jar the link itself deployed last are replaced.

## [1.0.1] - 2026-11-02

Databases: a project can now have its own MariaDB, started with the network and wired into plugin configs.

### Added

- **MariaDB instance type.** `mpl create demo/db --type mariadb` (or *Add instance → Database → mariadb* in the GUI).
  The first start creates the data directory, a database named after the project and a user `mpl` with a generated
  password.
  - Uses the `mariadbd` on your `PATH` when there is one. Otherwise MariaDB 11.8.3, 11.4.5 or 10.11.11 is downloaded
    once, checksum verified, and cached.
  - Listens on `127.0.0.1` only. `--bind-all` opens it to other machines; `root` is never reachable over the network.
  - `mpl up` starts the database before servers and proxies, and `mpl down` stops it last.
- **Plugin database binding.** `mpl plugin bind` writes the database connection into a plugin's config on every start
  and network sync, for the servers (and proxies) the plugin is linked to:
  ```bash
  mpl plugin bind -P demo Shop -f plugins/Shop/config.yml \
    -s storage.host={host} -s storage.port={port} -s storage.database={database} \
    -s storage.user={user} -s storage.password={password}
  ```
  Templates: `{host}` `{port}` `{database}` `{user}` `{password}` `{jdbc}`. Supports `.yml`, `.toml` and
  `.properties` files. The config file must already exist, so start the server once first.
- **`mpl db` commands.** `mpl db info`, `mpl db sql <instance> "<sql>" [--root]` and `mpl db reset`.
- **GUI: Connection tab** on database instances.
  - Host, database, user, password and JDBC URL, with copy buttons.
  - A table browser: click a table to run `SELECT * … LIMIT 200`.
  - A SQL box with results shown as a table (NULLs dimmed, long values truncated, row count).
  - A *Reset database* button.
  - The link-plugin dialog has an optional database binding.
- **MCP tools** for AI agents: `db_info`, `db_query`, `db_reset` and `bind_plugin_database`. `create_instance` accepts
  `type=mariadb`. The `mpl-plugin-test` skill documents the flow.
- **Docs:** new [Databases](docs/database.md) page; CLI, architecture and AI agent docs updated.

### Notes

- Plugin config files that do not exist yet are left alone, because creating one would stop the plugin from writing
  its defaults. Start the server once, then bind.
- Existing projects keep working: all new settings have defaults, so old project and instance files load unchanged.
- The daemon build changes with this release. If an older daemon is running, `mpl` restarts it when idle, and warns
  instead when instances are running; run `mpl shutdown` to switch over.

SHA-256 of `mpl-1.0.1.zip`: `30acdf3dcf09f2fbc1c7ebdcac32bc5174beacd0eb87380741752f583b5c737c`

## [1.0.0] - 2026-11-01

First release.

### Added

- Projects with servers (Paper, Purpur, Folia, Spigot) and proxies (Velocity, Waterfall, BungeeCord), downloaded
  and checksum verified. EULA, offline mode and ports are set up automatically.
- Proxy networks that configure themselves on every start; any server can be switched out of the network to run
  standalone.
- Live consoles in real terminals, embedded in the GUI or popped out, that keep running when the window closes.
- Plugin links with auto-deploy: new builds are copied to the right servers, old versions are removed and the
  servers restart.
- SoulFire bots and a built-in offline Minecraft client that join the network automatically.
- Automatic Java selection per instance, downloading missing JDKs from Adoptium.
- Desktop GUI, `mpl` command line and an MCP server for AI agents, all talking to one background daemon.

[Unreleased]: https://github.com/l299l/mcpluginlab/compare/v1.0.1...HEAD
[1.0.1]: https://github.com/l299l/mcpluginlab/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/l299l/mcpluginlab/releases/tag/v1.0.0
