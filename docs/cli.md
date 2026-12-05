# CLI reference

Instances are addressed as `project/name`. Commands that take instance names also accept bare names together
with `-P project` or the `MPL_PROJECT` variable. `mpl <command> --help` shows every option.

## Daemon and apps

| Command | |
|---|---|
| `mpl gui` | Open the desktop app |
| `mpl desktop` | Add McPluginLab with its icon to the application menu |
| `mpl mcp` | Run the MCP server on stdio |
| `mpl daemon` | Run the daemon in the foreground (normally started automatically) |
| `mpl shutdown` | Stop all instances and the daemon (it starts again on the next command) |

## Projects

| Command | |
|---|---|
| `mpl project ls` | List projects |
| `mpl project create <name> [--dir <folder>]` | Create a project |
| `mpl project set <name> [--online-mode true\|false] [--dir <folder>]` | Change online mode or move the project's folders |
| `mpl project rm <name> [--delete-files]` | Remove a project and its instances |
| `mpl up <project> [instances...] [-g group] [--no-wait]` | Start proxies and servers, then bots and clients once the servers are ready |
| `mpl down <project> [instances...] [-g group] [--no-wait]` | Stop bots and clients, then proxies, then servers |

## Groups

Groups are folders of instances inside a project. `mpl up` and `mpl down` take `-g group` to start or stop one.

| Command | |
|---|---|
| `mpl group ls -P <project>` | Groups and their instances |
| `mpl group create -P <project> <group>` | Create an empty group |
| `mpl group rename -P <project> <group> [new-name] [--position n]` | Rename a group or move it (0 = first) |
| `mpl group rm -P <project> <group>` | Remove a group; its instances stay and become ungrouped |
| `mpl set <instance> -g <group>` | Move an instance into a group (created if missing); `-g ''` takes it out |

## Instances

```
mpl create <project/name> [options]
```

| Option | |
|---|---|
| `-t, --type` | `paper` (default), `folia`, `purpur`, `spigot`, `velocity`, `waterfall`, `bungeecord`, `mariadb`, `soulfire`, `client` |
| `-v, --version`, `--build` | Default: latest stable |
| `-p, --port`, `-m, --memory` | Default: next free port; 2G for servers, 512M for proxies |
| `--dir`, `--jar` | Use an existing folder and jar instead of downloading |
| `--java` | Pin a Java executable instead of automatic selection |
| `--online` | Keep `online-mode=true` |
| `--proxied` | Put the server behind the project's proxy (servers are standalone by default) |
| `-g, --group` | Put the instance in a group of the project (created if missing) |
| `--target` | Bots and clients: instance to connect to |
| `--count`, `--prefix`, `--accounts`, `--protocol` | Bots: how many, name prefix, explicit names, protocol version |
| `--sf key=value` | Bots: any SoulFire setting, repeatable (see [Bots and clients](bots-and-clients.md)) |
| `--username` | Client: offline player name |
| `--database`, `--bind-all` | MariaDB: database name (default: project name), listen on all interfaces |

| Command | |
|---|---|
| `mpl ls` | All instances with type, version, port, state and pid |
| `mpl set <instance> [--proxied true\|false] [-p port] [-m memory] [--jvm-args '…'] [-g group]` | Change instance settings |
| `mpl set <bots> [--target t] [--count n] [--prefix p] [--accounts a,b] [--protocol v] [--sf key=value]...` | Change bot settings; `--sf key=` removes a setting |
| `mpl set <client> [--target t] [--username name]` | Change the client's player or join target (`--target ''` opens the main menu) |
| `mpl bot-flags <bots>` | Every SoulFire setting with its default and description |
| `mpl rm <instance> [--delete-files]` | Remove an instance |
| `mpl start\|restart <instances...> [-w] [-e regex] [--expect-in instance] [--timeout s]` | Start; `-w` waits until ready, `-e` also waits for a log line |
| `mpl stop\|kill <instances...>` | Stop gracefully or kill |
| `mpl versions <software>` | Available versions of a server, proxy, `mariadb`, `soulfire` or `minecraft` |
| `mpl java` | Java installations found or downloaded |

## Consoles and logs

| Command | |
|---|---|
| `mpl send <instance> <command> [-e regex] [--expect-in instance] [--timeout s]` | Send a console command and optionally wait for a reply |
| `mpl bot <bots-instance> <command> [-b Bot1,Bot2] [-e regex] [--expect-in instance]` | Send a SoulFire command to bots |
| `mpl logs <instance> [-n lines] [-f]` | Print or follow console output |
| `mpl wait <instance> <regex> [--since cursor] [--timeout s]` | Wait for a log line |
| `mpl attach <instance>` | Attach this terminal to the console; `Ctrl+]` detaches |
| `mpl open <instance> [--terminal konsole]` | Open the console in a new terminal window |

## Database

| Command | |
|---|---|
| `mpl db info <instance>` | Connection details of a MariaDB instance |
| `mpl db sql <instance> "<sql>" [--root]` | Run SQL |
| `mpl db reset <instance>` | Drop and recreate the project database |
| `mpl plugin bind -P <project> <plugin> -f <file> -s key={template}...` | Write the database connection into a plugin config (`--clear` removes it) |

See [Databases](database.md).

## Plugins, network and files

| Command | |
|---|---|
| `mpl plugin ls -P <project>` | Plugin links with current and deployed jar |
| `mpl plugin add -P <project> <name> <source> [-t target]... [--manual] [--no-restart]` | Link a jar, glob or folder |
| `mpl plugin rm -P <project> <name>` | Remove a link |
| `mpl deploy -P <project> [plugin]` | Deploy now |
| `mpl network sync -P <project>` | Rewrite proxy and backend config and reload the proxy |
| `mpl file ls <instance> [path]` | List files |
| `mpl file cat <instance> <path>` | Print a file |
| `mpl file write <instance> <path> < file` | Replace a file with stdin |

## Environment

| Variable | |
|---|---|
| `MPL_PROJECT` | Default project for bare instance names |
| `MPL_HOME`, `MPL_CACHE` | State and cache folders |
| `MPL_TERMINAL` | Terminal used by **Pop out** and `mpl open` (default `konsole`) |
