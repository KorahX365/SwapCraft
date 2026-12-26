# SwapCraft

![SwapCraft Banner](swapcraft_banner_32_9.png)

SwapCraft lets a group of friends host a shared Minecraft world without renting a dedicated server or staying stuck on the first player who opened the world.

Instead of keeping the session on a weak or overloaded PC, SwapCraft monitors each connected player's available RAM, CPU load, and core count, and moves hosting duties to the freest machine without kicking players back to the multiplayer menu.

### Key features (`v1.1.0`)
- **100% P2P zero-kick handoff:** prewarms the incoming host's Hopline session before leaving the old world (`ClientboundTransferPacket` on `1.20.5+`, automatic reconnect on `1.20.1–1.20.4`) with no manual invite copying.
- **Smart auto-swap + manual `Pass Host`:** evaluates auto-swap when a new player joins (or continuously if toggled), requiring at least 50% higher score and +25 points to prevent ping-ponging, plus a busy-PC confirmation prompt.
- **OP & LAN cheats:** grant/revoke OP per player right from the Hub and optionally enable commands when publishing after a handoff.
- **Anti-`Alt+F4` periodic backups:** silently syncs periodic snapshots to the highest-scoring guest so they can click **Resume Backup** if the host crashes or closes abruptly.
- **Editable World Code + active session detection:** every world has a persistent code (`SWP-XXXX-XXXX`); if a friend opens their copy while you're already hosting, SwapCraft offers to join your live session.
- **Cross-version Friends List (non-premium friendly):** add friends by code or 1-click `+Friend` in-game, see their live status and Minecraft version, and join open worlds or public servers (version-guarded).
- **In-game Hub (`Y`):** press `Y` (rebindable in Controls) or open from Hopline's status menu to view live scores, a real-time session score graph, detailed settings, and player controls.

### Requirements
- Fabric Loader, Fabric API, Fabric Language Kotlin, and [Hopline](https://github.com/KorahX365/hopline/releases) (`1.2.2+` for 100% P2P prewarm) on Minecraft `1.20.1 – 26.4.1`.
- Optional anonymous telemetry (`Stats: ON/OFF` in Settings) and lightweight presence/world-code discovery via Cloudflare Workers (`swapcraft-telemetry` & `swapcraft-presence`).

### Links
- Website: [mods.korahx.com/swapcraft](https://mods.korahx.com/swapcraft)
- Socials: [GitHub](https://github.com/KorahX365) · [YouTube](https://www.youtube.com/@KorahX) · [Twitch](https://www.twitch.tv/korahx_) · [X](https://x.com/korahx_) · [Instagram](https://instagram.com/korahx) · [TikTok](https://www.tiktok.com/@korahx_) · `hola@korahx.com`
