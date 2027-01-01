// Server key gratis (Cloudflare Worker "renderkode-key"). Binding: DB (D1), PRIVATE_JWK (secret).
const reply = (status, body) => Response.json(body, { status, headers: { "cache-control": "no-store" } });

// WebCrypto menghasilkan r||s, Android butuh format DER
function der(raw) {
  const int = b => { let i = 0; while (i < b.length - 1 && !b[i]) i++; b = [...b.slice(i)]; if (b[0] & 128) b.unshift(0); return [2, b.length, ...b]; };
  const body = [...int(raw.slice(0, 32)), ...int(raw.slice(32))];
  return [48, body.length, ...body];
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method !== "POST" || url.pathname !== "/gratis") return reply(404, { error: "Tidak ditemukan" });
    let id;
    try { id = (await request.json()).id; } catch { return reply(400, { error: "Permintaan salah" }); }
    if (typeof id !== "string" || !/^[0-9A-F]{12}$/.test(id)) return reply(400, { error: "ID tidak valid" });

    const now = Date.now();
    const stamp = ms => new Date(ms).toISOString().replace(/[-T:]/g, "").slice(0, 12);
    let row = await env.DB.prepare("SELECT expiry, key FROM claims WHERE device = ?").bind(id).first();
    if (!row) {
      const ip = request.headers.get("cf-connecting-ip") || "-";
      const used = await env.DB.prepare("SELECT COUNT(*) AS n FROM claims WHERE ip = ? AND created > ?").bind(ip, now - 86400000).first();
      if (used.n >= 20) return reply(429, { error: "Terlalu banyak klaim dari jaringan ini. Coba besok." });
      const expiry = stamp(now + 86400000);
      const priv = await crypto.subtle.importKey("jwk", JSON.parse(env.PRIVATE_JWK), { name: "ECDSA", namedCurve: "P-256" }, false, ["sign"]);
      const raw = new Uint8Array(await crypto.subtle.sign({ name: "ECDSA", hash: "SHA-256" }, priv, new TextEncoder().encode("RK1|" + id + "|" + expiry)));
      const key = expiry + "." + btoa(String.fromCharCode(...der(raw))).replace(/\+/g, "-").replace(/\//g, "_");
      // OR IGNORE: dua permintaan bersamaan tetap hanya menghasilkan satu klaim
      await env.DB.prepare("INSERT OR IGNORE INTO claims (device, expiry, key, ip, created) VALUES (?, ?, ?, ?, ?)").bind(id, expiry, key, ip, now).run();
      row = await env.DB.prepare("SELECT expiry, key FROM claims WHERE device = ?").bind(id).first();
    }
    if (row.expiry < stamp(now)) return reply(409, { error: "Key gratis untuk HP ini sudah dipakai" });
    return reply(200, { key: row.key });
  }
};
