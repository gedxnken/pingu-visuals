package de.gedxnken.styles;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;

/** Merkt sich private Nachrichten je Server, nur auf diesem PC. */
public final class Msgs {
	static final int PER_PARTNER = 200;
	static final int PARTNERS = 80;
	private static final long LEFT_MS = 20_000;
	private static final long SETTLE_MS = 3_000;
	private static final Gson GSON = new Gson();
	private static final Path FILE = StyleConfig.DIR.resolve("messages.json");
	private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter OLDER = DateTimeFormatter.ofPattern("dd.MM. HH:mm");

	private static final String NAME = "(?<name>\\.?[A-Za-z0-9_]{2,20})";
	private static final String ME = "(?:you|me|du|dir|dich|mir|mich|ich)";
	private static final String ARROW = "\\s*(?:->|→|➜|➡|➠)\\s*";
	/** Vor dem Pfeil darf kein Doppelpunkt stehen, sonst könnte jeder im Chat eine Nachricht vortäuschen. */
	private static final List<Pattern> IN = List.of(
			Pattern.compile("^(?:[^:]*[^A-Za-z0-9_.:])?" + NAME + ARROW + ME + "\\s*:\\s*(?<text>.+)$", Pattern.CASE_INSENSITIVE),
			Pattern.compile("^" + NAME + " (?:whispers to you|flüstert dir(?: zu)?):\\s*(?<text>.+)$", Pattern.CASE_INSENSITIVE));
	private static final List<Pattern> OUT = List.of(
			Pattern.compile("^(?:[^:]*[^A-Za-z0-9_.:])?" + ME + ARROW + "(?:[^:]*[^A-Za-z0-9_.:])?" + NAME + "\\s*:\\s*(?<text>.+)$", Pattern.CASE_INSENSITIVE),
			Pattern.compile("^(?:You whisper to|Du flüsterst) " + NAME + "(?: zu)?:\\s*(?<text>.+)$", Pattern.CASE_INSENSITIVE));

	static final class Message {
		boolean out;
		String text;
		long time;
	}

	record Parsed(String name, boolean out, String text) {
	}

	record Line(String partner, Message message) {
	}

	/** So liegt es in der Datei: Server, Name, Nachrichten. */
	static final class Data {
		Map<String, Map<String, List<Message>>> servers = new LinkedHashMap<>();
	}

	private static Data data;
	private static String server;
	private static long lastSeen;
	private static long joined;

	private Msgs() {
	}

	private static Data data() {
		if (data == null) {
			data = new Data();

			if (Files.exists(FILE)) {
				try (Reader reader = Files.newBufferedReader(FILE)) {
					Data loaded = GSON.fromJson(reader, Data.class);

					if (loaded != null && loaded.servers != null) {
						data = loaded;
					}
				} catch (IOException | JsonParseException e) {
					GedxnkenStyles.LOGGER.warn("MSG-Verlauf nicht lesbar, es wird ein neuer angelegt", e);

					try {
						Files.move(FILE, FILE.resolveSibling("messages-defekt.json"), StandardCopyOption.REPLACE_EXISTING);
					} catch (IOException failed) {
						GedxnkenStyles.LOGGER.warn("Alter MSG-Verlauf nicht gesichert", failed);
					}
				}
			}
		}

		return data;
	}

	/** Erst in eine zweite Datei, damit bei einem Absturz nicht alles weg ist. */
	private static void save() {
		String json = GSON.toJson(data());
		GedxnkenStyles.WORKER.execute(() -> {
			synchronized (Msgs.class) {
				try {
					Files.createDirectories(FILE.getParent());
					Path next = FILE.resolveSibling("messages.json.neu");

					try (Writer writer = Files.newBufferedWriter(next)) {
						writer.write(json);
					}

					Files.move(next, FILE, StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException e) {
					GedxnkenStyles.LOGGER.warn("MSG-Verlauf nicht gespeichert", e);
				}
			}
		});
	}

	/** Der Name des Servers ohne Port, auf "play." und die Hauptadresse gehört derselbe Verlauf. */
	static String key(String address) {
		String host = address.toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "");
		String[] parts = host.split("\\.");
		return parts.length > 2 && !host.matches("[\\d.]+") ? parts[parts.length - 2] + "." + parts[parts.length - 1] : host;
	}

	private static String current() {
		ServerInfo info = MinecraftClient.getInstance().getCurrentServerEntry();
		return info == null || info.address == null ? null : key(info.address);
	}

	/** Liest eine Chatzeile. null, wenn es keine private Nachricht ist. */
	static Parsed parse(String line) {
		// Server verstecken gern unsichtbare Zeichen im Namen.
		String plain = line.replaceAll("§.", "").replaceAll("[\\u200B-\\u200F\\u2060\\uFEFF]", "").trim();

		for (Pattern pattern : OUT) {
			Matcher matcher = pattern.matcher(plain);

			if (matcher.matches()) {
				return new Parsed(matcher.group("name"), true, matcher.group("text").trim());
			}
		}

		for (Pattern pattern : IN) {
			Matcher matcher = pattern.matcher(plain);

			if (matcher.matches()) {
				return new Parsed(matcher.group("name"), false, matcher.group("text").trim());
			}
		}

		return null;
	}

	static void onMessage(String line) {
		String address = current();
		Parsed parsed = address == null || !StyleConfig.get().msgHistory ? null : parse(line);

		if (parsed != null) {
			add(address, parsed, System.currentTimeMillis());
			save();
		}
	}

	static void add(String address, Parsed parsed, long time) {
		Map<String, List<Message>> partners = data().servers.computeIfAbsent(address, key -> new LinkedHashMap<>());
		String name = partners.keySet().stream().filter(parsed.name::equalsIgnoreCase).findFirst().orElse(parsed.name);
		List<Message> messages = partners.computeIfAbsent(name, key -> new ArrayList<>());
		Message message = new Message();
		message.out = parsed.out;
		message.text = parsed.text;
		message.time = time;
		messages.add(message);

		while (messages.size() > PER_PARTNER) {
			messages.remove(0);
		}

		while (partners.size() > PARTNERS) {
			partners.remove(partners.entrySet().stream().min(Comparator.comparingLong(entry -> last(entry.getValue()))).orElseThrow().getKey());
		}
	}

	private static long last(List<Message> messages) {
		return messages.isEmpty() ? 0 : messages.get(messages.size() - 1).time;
	}

	/** Gespräche auf diesem Server, das neueste zuerst. */
	static List<String> partners(String address) {
		Map<String, List<Message>> partners = address == null ? Map.of() : data().servers.getOrDefault(address, Map.of());
		return partners.entrySet().stream().sorted(Comparator.comparingLong((Map.Entry<String, List<Message>> entry) -> last(entry.getValue())).reversed())
				.map(Map.Entry::getKey).toList();
	}

	static List<String> partners() {
		return partners(current());
	}

	static List<Message> messages(String partner) {
		String address = current();
		return address == null ? List.of() : data().servers.getOrDefault(address, Map.of()).getOrDefault(partner, List.of());
	}

	static void delete(String partner) {
		Map<String, List<Message>> partners = data().servers.get(current());

		if (partners != null && partners.remove(partner) != null) {
			save();
		}
	}

	/** Die letzten Nachrichten aus allen Gesprächen, die älteste zuerst. */
	static List<Line> latest(String address, int count) {
		List<Line> lines = new ArrayList<>();
		data().servers.getOrDefault(address, Map.of()).forEach((partner, messages) -> messages.forEach(message -> lines.add(new Line(partner, message))));
		lines.sort(Comparator.comparingLong(line -> line.message.time));
		return lines.subList(Math.max(0, lines.size() - count), lines.size());
	}

	static String time(long time) {
		LocalDateTime then = LocalDateTime.ofInstant(Instant.ofEpochMilli(time), ZoneId.systemDefault());
		return then.format(then.toLocalDate().equals(LocalDateTime.now().toLocalDate()) ? TODAY : OLDER);
	}

	/**
	 * Zeigt den Verlauf nach dem Beitreten einmal. Ein Wechsel zwischen den Servern eines Netzwerks zählt nicht, dabei ist die
	 * Welt nur kurz weg.
	 */
	static void tick(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			return;
		}

		String address = current();
		long now = System.currentTimeMillis();

		if (address != null && (!address.equals(server) || now - lastSeen > LEFT_MS)) {
			joined = now;
		}

		server = address;
		lastSeen = now;

		if (joined > 0 && now - joined > SETTLE_MS) {
			joined = 0;

			if (address != null && StyleConfig.get().enabled && StyleConfig.get().msgHistory && StyleConfig.get().msgJoin > 0) {
				report(address, StyleConfig.get().msgJoin).forEach(line -> client.player.sendMessage(Text.literal(line), false));
			}
		}
	}

	static List<String> report(String address, int count) {
		List<Line> lines = latest(address, count);
		List<String> result = new ArrayList<>();

		if (!lines.isEmpty()) {
			result.add("§b[Pingu] §7" + Lang.t("Deine letzten Nachrichten"));
			lines.forEach(line -> result.add("§8" + time(line.message.time) + " " + (line.message.out ? "§7" + Lang.t("Du") + " §8-> §f" + line.partner : "§f" + line.partner + " §8-> §7" + Lang.t("Du"))
					+ "§8: §7" + line.message.text.replace("§", "")));
		}

		return result;
	}
}
