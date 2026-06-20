# Peek Containers

A client-side [Fabric](https://fabricmc.net/) mod for **Minecraft 26.2** that lets
you press a hotkey to see a container's contents **without opening it** — the
items appear as a small chest-style overlay near the top of the screen.

> Default hotkey: **`C`** (rebindable under Controls → Miscellaneous).

## Requirements

- Minecraft **26.2**
- **Fabric Loader** `>= 0.19.0`
- **Fabric API** `0.152.2+26.2`
- **Java 25**

## How it works

The mod picks the lowest-impact way to read a container, depending on where you
are. All three paths were derived by decompiling 26.2, not from docs.

| Situation | Method | Side effects |
|-----------|--------|--------------|
| **Singleplayer** | Reads the integrated server's block entity directly | None |
| **Multiplayer, creative** | `PickItemFromBlock` with data — the server bakes the contents into a picked item; the mod reads it and restores your inventory | None (no chest animation) |
| **Multiplayer, survival** | Briefly opens the container via `UseItemOn`, captures the contents packet, and closes it — the GUI never appears | The chest **does** animate + play its open sound server-side (lid, `CONTAINER_OPEN` game event, trapped-chest redstone). This is unavoidable: a vanilla server only sends a survival client a container's contents by opening a menu. |

### Why survival multiplayer can't be silent

On a vanilla server the client never receives a chest's contents until the
server opens a menu for it, and opening the menu trips the chest's
`ContainerOpenersCounter` (animation + sound + game event) — server-side, before
any packet reaches the client. The zero-side-effect paths that do exist
(creative pick-with-data, op-only NBT query, spectator open) are all gated on
authoritative server state the client cannot forge. There is no fake-packet
trick; it's a deliberate part of the game's design.

## Configuration

`config/peekcontainers.json` (created on first run):

```json
{
  "silentInCreative": true,
  "skipTrappedChests": true,
  "displaySeconds": 6
}
```

- `silentInCreative` — in multiplayer creative, use the silent pick-block path.
- `skipTrappedChests` — in survival, refuse to peek trapped chests so it can't
  trigger redstone.
- `displaySeconds` — how long the overlay stays up.

## Supported containers

Chests (incl. trapped/double), barrels, shulker boxes, furnaces/blast
furnaces/smokers, hoppers, droppers, dispensers, brewing stands — anything with
an inventory.

## Building

Requires JDK 25.

```sh
./gradlew build
```

The mod jar is produced at `build/libs/peekcontainers-*.jar`. Drop it into
`.minecraft/mods` alongside Fabric API.

## License

[MIT](LICENSE)
