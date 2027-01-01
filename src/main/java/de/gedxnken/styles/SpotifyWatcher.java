package de.gedxnken.styles;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;

/**
 * Liest von der Spotify-App auf diesem PC den laufenden Song samt Position. Windows: Mediensteuerung
 * des Systems, macOS: AppleScript, Linux: playerctl. Kein Login nötig.
 */
final class SpotifyWatcher {
	/** Stand zum Zeitpunkt receivedAt. */
	record Track(String artist, String title, long durationMs, long positionMs, boolean playing, long receivedAt) {
		long now() {
			return positionMs + (playing ? System.currentTimeMillis() - receivedAt : 0);
		}

		boolean sameSong(Track other) {
			return other != null && artist.equals(other.artist) && title.equals(other.title);
		}
	}

	private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
	private static final String APPLE_SCRIPT = """
			if application "Spotify" is not running then return "NONE"
			tell application "Spotify"
				if player state is stopped then return "NONE"
				set t to current track
				set d to character id 9
				set u to ""
				try
					set u to (artwork url of t) as string
				end try
				return "SONG" & d & (artist of t) & d & (name of t) & d & (duration of t) & d & (round ((player position) * 1000)) & d & (player state as string) & d & u
			end tell""";
	/** Fragt Windows einmal pro Sekunde und beendet sich zusammen mit Minecraft. */
	private static final String POWERSHELL = """
			param([int]$GamePid, [string]$CommandFile)
			$ErrorActionPreference = 'Stop'
			[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false
			Add-Type -AssemblyName System.Runtime.WindowsRuntime
			$asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
				$_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and
				$_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' } | Select-Object -First 1
			function Await($operation, $type) {
				$task = $asTask.MakeGenericMethod($type).Invoke($null, @($operation))
				$task.Wait() | Out-Null
				$task.Result
			}
			$managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
			$propertiesType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType = WindowsRuntime]
			$manager = Await ($managerType::RequestAsync()) $managerType
			# Das Cover liegt hinter einer reinen Schnittstelle, die PowerShell nur per Reflection aufrufen kann.
			# Klappt das auf einem PC nicht, laufen Songtitel und Lyrics trotzdem weiter.
			try {
				$referenceType = [Windows.Storage.Streams.IRandomAccessStreamReference, Windows.Storage.Streams, ContentType = WindowsRuntime]
				$streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
				$asStream = [System.IO.WindowsRuntimeStreamExtensions].GetMethods() | Where-Object {
					$_.Name -eq 'AsStreamForRead' -and $_.GetParameters().Count -eq 1 } | Select-Object -First 1
			} catch { }
			function Read-Cover($reference) {
				$stream = Await ($referenceType.GetMethod('OpenReadAsync').Invoke($reference, @())) $streamType
				$source = $asStream.Invoke($null, @($stream))
				$memory = New-Object System.IO.MemoryStream
				$source.CopyTo($memory)
				$source.Dispose()
				[Convert]::ToBase64String($memory.ToArray())
			}
			# Lautstärke nur von Spotify, so wie im Lautstärkemixer von Windows. Wird erst beim ersten Mal übersetzt.
			$mixerCode = @'
			using System;
			using System.Diagnostics;
			using System.Runtime.InteropServices;

			public static class PinguMixer {
				[ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")] class Enumerator { }
				[Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)] interface IEnumerator {
					[PreserveSig] int EnumAudioEndpoints(int flow, int states, out IDevices devices);
				}
				[Guid("0BD7A1BE-7A1A-44DB-8397-CC5392387B5E"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)] interface IDevices {
					[PreserveSig] int GetCount(out int count);
					[PreserveSig] int Item(int index, out IDevice device);
				}
				[Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)] interface IDevice {
					[PreserveSig] int Activate(ref Guid id, int context, IntPtr options, [MarshalAs(UnmanagedType.IUnknown)] out object result);
				}
				[Guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)] interface IManager {
					[PreserveSig] int Skip1();
					[PreserveSig] int Skip2();
					[PreserveSig] int GetSessionEnumerator(out ISessions sessions);
				}
				[Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)] interface ISessions {
					[PreserveSig] int GetCount(out int count);
					[PreserveSig] int GetSession(int index, [MarshalAs(UnmanagedType.IUnknown)] out object session);
				}
				[Guid("BFB7FF88-7239-4FC9-8FA2-07C950BE9C6D"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)] interface ISession {
					[PreserveSig] int Skip1();
					[PreserveSig] int Skip2();
					[PreserveSig] int Skip3();
					[PreserveSig] int Skip4();
					[PreserveSig] int Skip5();
					[PreserveSig] int Skip6();
					[PreserveSig] int Skip7();
					[PreserveSig] int Skip8();
					[PreserveSig] int Skip9();
					[PreserveSig] int Skip10();
					[PreserveSig] int Skip11();
					[PreserveSig] int GetProcessId(out int id);
				}
				[Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)] interface IVolume {
					[PreserveSig] int SetMasterVolume(float level, ref Guid context);
					[PreserveSig] int GetMasterVolume(out float level);
				}

				/** level unter 0 liest nur. Zurück kommt der neue Stand oder -1, wenn Spotify keinen Ton hat. */
				public static float Volume(float level) {
					float result = -1;
					IDevices devices;
					((IEnumerator) new Enumerator()).EnumAudioEndpoints(0, 1, out devices);
					int deviceCount;
					devices.GetCount(out deviceCount);
					for (int d = 0; d < deviceCount; d++) {
						IDevice device;
						devices.Item(d, out device);
						Guid id = typeof(IManager).GUID;
						object manager;
						if (device.Activate(ref id, 23, IntPtr.Zero, out manager) != 0) continue;
						ISessions sessions;
						((IManager) manager).GetSessionEnumerator(out sessions);
						int count;
						sessions.GetCount(out count);
						for (int i = 0; i < count; i++) {
							object session;
							sessions.GetSession(i, out session);
							int process;
							((ISession) session).GetProcessId(out process);
							try {
								if (!Process.GetProcessById(process).ProcessName.Equals("Spotify", StringComparison.OrdinalIgnoreCase)) continue;
							} catch (ArgumentException) { continue; }
							IVolume volume = (IVolume) session;
							Guid none = Guid.Empty;
							if (level >= 0) volume.SetMasterVolume(Math.Min(1f, level), ref none);
							volume.GetMasterVolume(out result);
						}
					}
					return result;
				}
			}
			'@
			function Set-SpotifyVolume($level) {
				if (-not ('PinguMixer' -as [type])) { Add-Type -TypeDefinition $mixerCode }
				$now = [PinguMixer]::Volume([float]::Parse($level, [Globalization.CultureInfo]::InvariantCulture))
				[Console]::Out.WriteLine("VOLUME`t" + $now.ToString([Globalization.CultureInfo]::InvariantCulture))
				[Console]::Out.Flush()
			}
			$lastSong = ''
			$lastCover = ''
			$tries = 0
			$session = $null
			while (Get-Process -Id $GamePid -ErrorAction SilentlyContinue) {
				$line = 'NONE'
				$cover = ''
				try {
					$session = $manager.GetSessions() | Where-Object { $_.SourceAppUserModelId -like '*Spotify*' } | Select-Object -First 1
					if ($session) {
						$song = Await ($session.TryGetMediaPropertiesAsync()) $propertiesType
						$time = $session.GetTimelineProperties()
						$playing = "$($session.GetPlaybackInfo().PlaybackStatus)" -eq 'Playing'
						$position = $time.Position.TotalMilliseconds
						if ($playing) { $position += ([DateTimeOffset]::UtcNow - $time.LastUpdatedTime).TotalMilliseconds }
						$state = if ($playing) { 'playing' } else { 'paused' }
						$line = (@('SONG', $song.Artist, $song.Title, [long]$time.EndTime.TotalMilliseconds, [long]$position, $state) -join "`t")
						$name = "$($song.Artist)|$($song.Title)"
						if ($name -ne $lastSong) { $lastSong = $name; $lastCover = ''; $tries = 0 }
						# Windows reicht das neue Bild oft erst kurz nach dem neuen Titel nach.
						if ($tries -lt 5 -and $song.Thumbnail) {
							$tries++
							try { $cover = Read-Cover $song.Thumbnail } catch { }
						}
					}
				} catch { }
				[Console]::Out.WriteLine($line)
				if ($cover -and $cover -cne $lastCover) { $lastCover = $cover; [Console]::Out.WriteLine("COVER`t$cover") }
				[Console]::Out.Flush()
				# Zwischen zwei Abfragen auf Tasten aus dem Spiel achten.
				for ($i = 0; $i -lt 10; $i++) {
					Start-Sleep -Milliseconds 100
					if (Test-Path -LiteralPath $CommandFile) {
						try {
							# Erst wegschieben, dann lesen: So geht ein neuer Befehl in der Zwischenzeit nicht verloren.
							$taken = "$CommandFile.jetzt"
							Move-Item -LiteralPath $CommandFile -Destination $taken -Force
							$command = (Get-Content -LiteralPath $taken -Raw).Trim()
							if ($command -like 'volume *') { Set-SpotifyVolume $command.Substring(7); continue }
							if ($session) {
								if ($command -eq 'next') { Await ($session.TrySkipNextAsync()) ([bool]) | Out-Null }
								elseif ($command -eq 'previous') { Await ($session.TrySkipPreviousAsync()) ([bool]) | Out-Null }
								elseif ($command -eq 'toggle') { Await ($session.TryTogglePlayPauseAsync()) ([bool]) | Out-Null }
							}
						} catch { }
						Start-Sleep -Milliseconds 250
						break
					}
				}
			}
			""";

	private static final Path COMMAND_FILE = StyleConfig.DIR.resolve("spotify-taste.txt");

	private static volatile Track current;
	private static volatile String status = "Warte auf Spotify ...";
	private static volatile Process process;
	/** Lautstärke von Spotify, 0 bis 1, oder -1, solange sie niemand kennt. */
	private static volatile double volume = -1;

	private SpotifyWatcher() {
	}

	static Track current() {
		return current;
	}

	static String status() {
		return status;
	}

	/** next, previous oder toggle. */
	static void send(String command) {
		send(command, false);
	}

	static double volume() {
		return volume;
	}

	static void askVolume() {
		if (OS.contains("win") && process != null) {
			GedxnkenStyles.WORKER.execute(() -> control("volume -1"));
		}
	}

	static void setVolume(double wanted) {
		double level = Math.round(Math.max(0, Math.min(1, wanted)) * 100) / 100.0;
		volume = level;
		GedxnkenStyles.WORKER.execute(() -> control("volume " + level));
	}

	/** quiet schreibt nichts in den Chat, im Esc-Menü sieht man es ja. */
	static void send(String command, boolean quiet) {
		if (current == null) {
			if (!quiet) {
				GedxnkenStyles.message("Spotify spielt gerade nichts.");
			}

			return;
		}

		if (!quiet) {
			GedxnkenStyles.message(switch (command) {
				case "next" -> "Nächster Song";
				case "previous" -> "Song zurück";
				default -> current.playing() ? "Pause" : "Weiter";
			});
		}

		GedxnkenStyles.WORKER.execute(() -> control(command));
	}

	private static void control(String command) {
		boolean loud = command.startsWith("volume ");

		try {
			if (OS.contains("win")) {
				// Umbenennen geht in einem Schritt, so liest das Skript nie eine halbe Datei.
				Path half = COMMAND_FILE.resolveSibling("spotify-taste.tmp");
				Files.writeString(half, command);
				Files.move(half, COMMAND_FILE, StandardCopyOption.REPLACE_EXISTING);
			} else if (OS.contains("mac")) {
				launch("osascript", "-e", "tell application \"Spotify\" to "
						+ (loud ? "set sound volume to " + Math.round(Double.parseDouble(command.substring(7)) * 100) : command.equals("toggle") ? "playpause" : command + " track"));
			} else {
				launch(loud ? new String[] {"playerctl", "--player=spotify", "volume", command.substring(7)}
						: new String[] {"playerctl", "--player=spotify", command.equals("toggle") ? "play-pause" : command});
			}
		} catch (IOException e) {
			GedxnkenStyles.LOGGER.warn("Spotify nicht gesteuert", e);
		}
	}

	private static void launch(String... command) throws IOException {
		new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
	}

	static void start() {
		Thread thread = new Thread(SpotifyWatcher::loop, "gedxnkenstyles-spotify");
		thread.setDaemon(true);
		thread.start();
		Runtime.getRuntime().addShutdownHook(new Thread(SpotifyWatcher::stopProcess));
	}

	private static void stopProcess() {
		Process running = process;

		if (running != null) {
			running.destroy();
		}
	}

	private static void loop() {
		while (true) {
			try {
				if (!StyleConfig.get().spotifyNeeded()) {
					current = null;
					Thread.sleep(1000);
				} else if (OS.contains("win")) {
					run(windowsCommand());
					Thread.sleep(5000);
				} else if (OS.contains("mac")) {
					run(List.of("osascript", "-e", APPLE_SCRIPT));
					Thread.sleep(1000);
				} else {
					run(List.of("playerctl", "--player=spotify", "metadata", "--format",
							"SONG\t{{artist}}\t{{title}}\t{{mpris:length}}\t{{position}}\t{{lc(status)}}\t{{mpris:artUrl}}"));
					Thread.sleep(1000);
				}
			} catch (InterruptedException e) {
				return;
			} catch (IOException e) {
				current = null;
				status = OS.contains("linux") ? "playerctl fehlt" : "Spotify-Abfrage fehlgeschlagen";
				GedxnkenStyles.LOGGER.warn("Spotify-Abfrage fehlgeschlagen: {}", e.toString());

				try {
					Thread.sleep(30_000);
				} catch (InterruptedException interrupted) {
					return;
				}
			}
		}
	}

	private static List<String> windowsCommand() throws IOException {
		Path script = StyleConfig.DIR.resolve("spotify.ps1");
		Files.createDirectories(StyleConfig.DIR);
		Files.writeString(script, POWERSHELL);
		Files.deleteIfExists(COMMAND_FILE);
		return List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File",
				script.toAbsolutePath().toString(), "-GamePid", Long.toString(ProcessHandle.current().pid()), "-CommandFile", COMMAND_FILE.toAbsolutePath().toString());
	}

	/** Liest Zeilen, bis das Programm endet oder die Lyrics abgeschaltet werden. */
	private static void run(List<String> command) throws IOException {
		Process started = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
		process = started;
		boolean any = false;

		try (BufferedReader reader = new BufferedReader(
				new InputStreamReader(started.getInputStream(), StandardCharsets.UTF_8))) {
			String line;

			while ((line = reader.readLine()) != null && StyleConfig.get().spotifyNeeded()) {
				any = true;
				accept(line);
			}
		} finally {
			started.destroy();
			process = null;
		}

		if (!any) {
			accept("NONE");
		}
	}

	static void accept(String line) {
		if (line.startsWith("VOLUME\t")) {
			volume = Double.parseDouble(line.substring(7));
			return;
		}

		if (line.startsWith("COVER\t")) {
			Cover.local(line.substring(6));
			return;
		}

		Track track = parse(line, System.currentTimeMillis(), !OS.contains("win") && !OS.contains("mac"));
		current = track;
		String[] parts = line.split("\t", -1);
		Cover.update(track, parts.length > 6 ? parts[6] : "");
		status = track == null ? "Spotify spielt nichts" : track.title + " - " + track.artist;
	}

	/** playerctl zählt in Mikro-, die anderen in Millisekunden. */
	static Track parse(String line, long now, boolean micros) {
		String[] parts = line.split("\t", -1);

		if (parts.length < 6 || !parts[0].equals("SONG") || parts[2].isBlank()) {
			return null;
		}

		try {
			long divisor = micros ? 1000 : 1;
			return new Track(parts[1].trim(), parts[2].trim(), number(parts[3]) / divisor, number(parts[4]) / divisor,
					parts[5].trim().equals("playing"), now);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static long number(String text) {
		return text.isBlank() ? 0 : (long) Double.parseDouble(text.trim().replace(',', '.'));
	}
}
