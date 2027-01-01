import { DurableObject } from "cloudflare:workers";
import { clean } from "./look.js";
import { MOJANG_KEYS } from "./mojang.js";

const TOKEN_MS = 24 * 60 * 60 * 1000;
const NONCE_MS = 2 * 60 * 1000;
/** Wer so lange nicht mehr da war, wird gelöscht. */
const KEEP_MS = 90 * 24 * 60 * 60 * 1000;
const MAX_IDS = 60;
const MAX_BODY = 6000;
const UUID = /^[0-9a-f]{32}$/;
const RSA = "RSASSA-PKCS1-v1_5";
const encoder = new TextEncoder();

/** Die Anfragen landen alle in einem Objekt, für ein paar hundert Spieler reicht das locker. */
export default {
	async fetch(request, env) {
		if (Number(request.headers.get("content-length") || 0) > MAX_BODY) {
			return json({ error: "too large" }, 413);
		}

		return env.WARDROBE.get(env.WARDROBE.idFromName("main")).fetch(request);
	},
};

const json = (body, status = 200) => new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json", "cache-control": "no-store" } });
const hex = (bytes) => [...new Uint8Array(bytes)].map((byte) => byte.toString(16).padStart(2, "0")).join("");

export class Wardrobe extends DurableObject {
	constructor(ctx, env) {
		super(ctx, env);
		this.mojang = env.MOJANG_KEYS ? [env.MOJANG_KEYS] : MOJANG_KEYS;
		this.sql = ctx.storage.sql;
		this.sql.exec("CREATE TABLE IF NOT EXISTS looks (id TEXT PRIMARY KEY, look TEXT NOT NULL, seen INTEGER NOT NULL)");
		/** Nur im Speicher und nur für das Bremsen von Spam. */
		this.hits = new Map();
		ctx.blockConcurrencyWhile(async () => {
			let secret = await ctx.storage.get("secret");

			if (!secret) {
				secret = hex(crypto.getRandomValues(new Uint8Array(32)));
				await ctx.storage.put("secret", secret);
			}

			this.key = await crypto.subtle.importKey("raw", encoder.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign", "verify"]);
		});
	}

	async fetch(request) {
		try {
			return await this.route(request);
		} catch (error) {
			return json({ error: "internal" }, 500);
		}
	}

	async route(request) {
		const path = `${request.method} ${new URL(request.url).pathname}`;
		const ip = request.headers.get("cf-connecting-ip") || "";

		switch (path) {
			case "GET /":
				return new Response("Pingu Visuals");
			case "GET /v1/challenge":
				return this.limited(`login ${ip}`, 20) || json({ nonce: await this.seal(`n.${hex(crypto.getRandomValues(new Uint8Array(12)))}`, NONCE_MS) });
			case "POST /v1/login":
				return this.limited(`login ${ip}`, 20) || this.login(await body(request));
			case "POST /v1/looks":
				return this.limited(`looks ${ip}`, 60) || this.looks(await body(request));
			case "PUT /v1/look":
			case "DELETE /v1/look": {
				const id = await this.player(request);
				return !id ? json({ error: "login" }, 401) : this.limited(`look ${id}`, 20) || this.store(id, request.method === "PUT" ? await body(request) : null);
			}
			default:
				return json({ error: "not found" }, 404);
		}
	}

	/** Höchstens most Anfragen je Minute. */
	limited(who, most) {
		const minute = Math.floor(Date.now() / 60000);

		if (this.minute !== minute) {
			this.minute = minute;
			this.hits.clear();
		}

		const count = (this.hits.get(who) || 0) + 1;
		this.hits.set(who, count);
		return count > most ? json({ error: "slow down" }, 429) : null;
	}

	/**
	 * Jeder Spieler bekommt von Mojang einen Schlüssel für signierten Chat, und Mojang unterschreibt, zu welcher UUID er gehört. Wer damit unsere
	 * Zufallszahl unterschreibt, ist dieser Spieler. Der Server muss dafür nirgends nachfragen.
	 */
	async login(data) {
		const { nonce, id, key, expires, signature, proof } = data || {};

		if (![nonce, id, key, signature, proof].every((value) => typeof value === "string") || !UUID.test(id) || !Number.isSafeInteger(expires) || !(await this.open(nonce))?.startsWith("n.")) {
			return json({ error: "bad login" }, 400);
		}

		if (expires < Date.now()) {
			return json({ error: "expired" }, 403);
		}

		try {
			const encoded = bytes(key);
			// So setzt auch das Spiel zusammen, was Mojang unterschreibt: UUID, Ablaufzeit, Schlüssel.
			const signed = new Uint8Array(24 + encoded.length);
			signed.set(id.match(/../g).map((pair) => parseInt(pair, 16)));
			new DataView(signed.buffer).setBigUint64(16, BigInt(expires));
			signed.set(encoded, 24);
			const genuine = await Promise.all(this.mojang.map((mojang) => verify(bytes(mojang), "SHA-1", bytes(signature), signed)));

			if (!genuine.includes(true) || !(await verify(encoded, "SHA-256", bytes(proof), encoder.encode(`pingu-visuals:${nonce}:${id}`)))) {
				return json({ error: "not you" }, 403);
			}
		} catch {
			return json({ error: "bad login" }, 400);
		}

		return json({ token: await this.seal(`p.${id}`, TOKEN_MS), id });
	}

	async player(request) {
		const text = await this.open((request.headers.get("authorization") || "").replace(/^Bearer /, ""));
		return text?.startsWith("p.") ? text.slice(2) : null;
	}

	store(id, data) {
		const now = Date.now();
		this.sql.exec("DELETE FROM looks WHERE seen < ?", now - KEEP_MS);

		if (data === null) {
			this.sql.exec("DELETE FROM looks WHERE id = ?", id);
			return json({ ok: true });
		}

		const look = clean(data);

		if (!look) {
			return json({ error: "bad look" }, 400);
		}

		this.sql.exec("INSERT INTO looks (id, look, seen) VALUES (?, ?, ?) ON CONFLICT (id) DO UPDATE SET look = excluded.look, seen = excluded.seen", id, JSON.stringify(look), now);
		return json({ ok: true });
	}

	looks(data) {
		const ids = Array.isArray(data?.ids) ? [...new Set(data.ids)].filter((id) => typeof id === "string" && UUID.test(id)).slice(0, MAX_IDS) : [];
		const looks = {};

		if (ids.length > 0) {
			for (const row of this.sql.exec(`SELECT id, look FROM looks WHERE id IN (${ids.map(() => "?").join(",")})`, ...ids)) {
				looks[row.id] = JSON.parse(row.look);
			}
		}

		return json({ looks });
	}

	/** Text mit Ablaufzeit und Unterschrift. */
	async seal(text, lasts) {
		const content = `${text}.${Date.now() + lasts}`;
		return `${content}.${hex(await crypto.subtle.sign("HMAC", this.key, encoder.encode(content)))}`;
	}

	async open(sealed) {
		const at = sealed.lastIndexOf(".");
		const content = sealed.slice(0, at);
		const signature = sealed.slice(at + 1);

		if (at < 1 || !/^[0-9a-f]{64}$/.test(signature)) {
			return null;
		}

		const seal = Uint8Array.from(signature.match(/../g), (pair) => parseInt(pair, 16));
		const split = content.lastIndexOf(".");
		return (await crypto.subtle.verify("HMAC", this.key, seal, encoder.encode(content))) && Number(content.slice(split + 1)) > Date.now() ? content.slice(0, split) : null;
	}
}

const bytes = (base64) => Uint8Array.from(atob(base64), (letter) => letter.charCodeAt(0));

async function verify(key, hash, signature, content) {
	return crypto.subtle.verify(RSA, await crypto.subtle.importKey("spki", key, { name: RSA, hash }, false, ["verify"]), signature, content);
}

async function body(request) {
	const text = await request.text();

	if (text.length > MAX_BODY) {
		return undefined;
	}

	try {
		return JSON.parse(text);
	} catch {
		return undefined;
	}
}
