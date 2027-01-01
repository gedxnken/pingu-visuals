package de.gedxnken.styles;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.time.Duration;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.encryption.PlayerKeyPair;
import net.minecraft.network.encryption.PlayerPublicKey;

/** Spricht mit dem kleinen Server aus dem Ordner server. Alles hier läuft im Hintergrund, nie im Spiel selbst. */
final class Cloud {
	static final String ADDRESS = address();
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private static String token;
	private static long tokenEnds;

	/** Der Server hat geantwortet, aber nicht mit ja. */
	static final class Refused extends IOException {
		private static final long serialVersionUID = 1;
		final int status;

		Refused(int status, String body) {
			super("Status " + status + ": " + body.substring(0, Math.min(200, body.length())));
			this.status = status;
		}
	}

	private Cloud() {
	}

	private static String address() {
		try (InputStream in = Cloud.class.getResourceAsStream("/assets/gedxnkenstyles/cloud.txt")) {
			String text = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
			return System.getProperty("pingu.cloud", text.startsWith("https://") ? text : "");
		} catch (IOException e) {
			return "";
		}
	}

	static boolean ready() {
		return !ADDRESS.isEmpty();
	}

	/** Die Looks zu diesen Spielern; wer keinen hat, fehlt. */
	static Map<UUID, StyleConfig> looks(Collection<UUID> players) throws IOException, InterruptedException {
		JsonArray ids = new JsonArray();
		Map<String, UUID> names = new HashMap<>();

		for (UUID player : players) {
			String id = player.toString().replace("-", "");
			ids.add(id);
			names.put(id, player);
		}

		JsonObject question = new JsonObject();
		question.add("ids", ids);
		Map<UUID, StyleConfig> result = new HashMap<>();
		send("POST", "/v1/looks", question, null).getAsJsonObject("looks").entrySet().forEach(entry -> {
			if (names.containsKey(entry.getKey()) && entry.getValue() instanceof JsonObject look) {
				result.put(names.get(entry.getKey()), SharedLook.unpack(look));
			}
		});
		return result;
	}

	/** look null löscht, was der Server über diesen Spieler weiß. */
	static synchronized void share(JsonObject look) throws IOException, InterruptedException {
		try {
			send(look == null ? "DELETE" : "PUT", "/v1/look", look, login());
		} catch (Refused e) {
			if (e.status == 401) {
				token = null;
			}

			throw e;
		}
	}

	/**
	 * Mojang gibt jedem Spieler einen Schlüssel für signierten Chat. Damit unterschreiben wir eine Zufallszahl vom Server. Der geheime Teil des
	 * Schlüssels und das Zugangstoken bleiben auf dem PC.
	 */
	private static String login() throws IOException, InterruptedException {
		if (token != null && System.currentTimeMillis() < tokenEnds) {
			return token;
		}

		MinecraftClient client = MinecraftClient.getInstance();
		UUID player = client.getSession().getUuidOrNull();
		JsonObject me = new JsonObject();

		try {
			PlayerKeyPair keys = client.getProfileKeys().fetchKeyPair().get(20, TimeUnit.SECONDS).orElse(null);

			if (keys == null || player == null) {
				throw new IOException("Kein Schlüssel von Mojang, vielleicht schaltet eine andere Mod signierten Chat ab");
			}

			String nonce = send("GET", "/v1/challenge", null, null).get("nonce").getAsString();
			String id = player.toString().replace("-", "");
			PlayerPublicKey.PublicKeyData data = keys.comp_742().comp_767();
			Signature proof = Signature.getInstance("SHA256withRSA");
			proof.initSign(keys.comp_741());
			proof.update(("pingu-visuals:" + nonce + ":" + id).getBytes(StandardCharsets.UTF_8));
			Base64.Encoder base64 = Base64.getEncoder();
			me.addProperty("nonce", nonce);
			me.addProperty("id", id);
			me.addProperty("key", base64.encodeToString(data.comp_770().getEncoded()));
			me.addProperty("expires", data.comp_769().toEpochMilli());
			me.addProperty("signature", base64.encodeToString(data.comp_771()));
			me.addProperty("proof", base64.encodeToString(proof.sign()));
		} catch (GeneralSecurityException | ExecutionException | TimeoutException e) {
			throw new IOException("Schlüssel von Mojang nicht benutzbar", e);
		}

		token = send("POST", "/v1/login", me, null).get("token").getAsString();
		tokenEnds = System.currentTimeMillis() + Duration.ofHours(20).toMillis();
		return token;
	}

	private static JsonObject send(String method, String path, JsonObject body, String login) throws IOException, InterruptedException {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(ADDRESS + path)).timeout(Duration.ofSeconds(15)).header("User-Agent", "PinguVisuals").header("Content-Type", "application/json")
				.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body.toString()));

		if (login != null) {
			request.header("Authorization", "Bearer " + login);
		}

		HttpResponse<String> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());

		if (response.statusCode() != 200) {
			throw new Refused(response.statusCode(), response.body());
		}

		try {
			return JsonParser.parseString(response.body()).getAsJsonObject();
		} catch (RuntimeException e) {
			throw new IOException("Antwort nicht lesbar", e);
		}
	}
}
