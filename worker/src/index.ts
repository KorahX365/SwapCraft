export interface Env {
  DB: D1Database;
}

const TTL_MS = 90_000;

function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "access-control-allow-origin": "*",
    },
  });
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: {
          "access-control-allow-origin": "*",
          "access-control-allow-methods": "GET, POST, OPTIONS",
          "access-control-allow-headers": "content-type",
        },
      });
    }

    const url = new URL(request.url);
    const now = Date.now();
    const cutoff = now - TTL_MS;

    if (request.method === "POST" && url.pathname === "/v1/presence") {
      const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
      if (!body || typeof body.friend_id !== "string" || body.friend_id.length < 4) {
        return json({ error: "invalid_friend_id" }, 400);
      }
      const friendId = body.friend_id.slice(0, 64);
      const playerName = String(body.player_name ?? "Player").slice(0, 32);
      const mcVersion = String(body.mc_version ?? "unknown").slice(0, 24);
      const mode = String(body.mode ?? "menu").slice(0, 24);
      const worldCode = typeof body.world_code === "string" ? body.world_code.slice(0, 32) : "";
      const joinTarget = typeof body.join_target === "string" ? body.join_target.slice(0, 2048) : "";

      await env.DB.prepare(
        `INSERT INTO presence (friend_id, player_name, mc_version, mode, world_code, join_target, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(friend_id) DO UPDATE SET
           player_name = excluded.player_name,
           mc_version = excluded.mc_version,
           mode = excluded.mode,
           world_code = excluded.world_code,
           join_target = excluded.join_target,
           updated_at = excluded.updated_at`
      )
        .bind(friendId, playerName, mcVersion, mode, worldCode, joinTarget, now)
        .run();

      return json({ ok: true });
    }

    if (request.method === "POST" && url.pathname === "/v1/friends/status") {
      const body = (await request.json().catch(() => null)) as { friend_ids?: unknown } | null;
      const ids = Array.isArray(body?.friend_ids)
        ? body.friend_ids.filter((x): x is string => typeof x === "string" && x.length > 0).slice(0, 64)
        : [];
      if (ids.length === 0) return json({ friends: [] });

      const placeholders = ids.map(() => "?").join(",");
      const rows = await env.DB.prepare(
        `SELECT friend_id, player_name, mc_version, mode, world_code, join_target, updated_at
         FROM presence
         WHERE friend_id IN (${placeholders}) AND updated_at >= ?`
      )
        .bind(...ids, cutoff)
        .all();

      return json({ friends: rows.results ?? [] });
    }

    if (request.method === "GET" && url.pathname === "/v1/world-session") {
      const code = url.searchParams.get("code")?.trim() ?? "";
      if (!code) return json({ session: null });

      const row = await env.DB.prepare(
        `SELECT friend_id, player_name, mc_version, mode, world_code, join_target, updated_at
         FROM presence
         WHERE world_code = ? AND updated_at >= ? AND join_target != ''
         ORDER BY updated_at DESC
         LIMIT 1`
      )
        .bind(code, cutoff)
        .first();

      return json({ session: row ?? null });
    }

    return json({ error: "not_found" }, 404);
  },
};
