# SwapCraft

![SwapCraft Banner](swapcraft_banner_32_9.png)

SwapCraft lets a group of friends host a shared Minecraft world without renting a dedicated server or staying stuck on the first player who opened the world.

Instead of keeping the session on a weak or overloaded PC, SwapCraft monitors each connected player's available RAM, CPU load, and core count, and moves hosting duties to the freest machine without kicking players back to the multiplayer menu.

### Why use it
- Better performance for everyone: if a player with a stronger, idle PC joins a friend's laggy session, the world moves automatically to the better machine.
- Stable sessions: a swap only happens when another player's PC scores at least 50% higher and 25 points above the current host, preventing constant back-and-forth transfers.
- No surprise interruptions: if a stronger PC is currently busy (high CPU usage or low free RAM), it asks the player in-game before taking over.
- In-game interface: open the SwapCraft Hub at any time (default key `J` — rebindable in Controls if it conflicts with another mod — or from Hopline's status menu) to view live host/peer scores and toggle auto-swap or busy prompts.

### What you need to know before downloading
- Requires Fabric Loader, Fabric API, Fabric Language Kotlin, and Hopline on both host and joining clients (Minecraft `1.20.1 – 26.4.1`).
- How transfers work: the current host saves the world, compresses a snapshot (using a bundled Rust native library for Windows/Linux x64, with a Java fallback), sends it to the new host over the active Minecraft/Hopline connection, and transfers connected players directly (`ClientboundTransferPacket` on 1.20.5+, automatic reconnect on 1.20.1–1.20.4).
- Network and data disclosure: SwapCraft only sends your local CPU load, free RAM, core count, and world save data to the current or incoming session host over the game connection. No third-party cloud storage or analytics servers are used (peer connectivity is handled by Hopline, which may use a NAT-traversal relay when direct P2P is unavailable).

### Links
- Website: [mods.korahx.com/swapcraft](https://mods.korahx.com/swapcraft)
- Socials: [GitHub](https://github.com/KorahX365) · [YouTube](https://www.youtube.com/@KorahX) · [Twitch](https://www.twitch.tv/korahx_) · [X](https://x.com/korahx_) · [Instagram](https://instagram.com/korahx) · [TikTok](https://www.tiktok.com/@korahx_) · `hola@korahx.com`

