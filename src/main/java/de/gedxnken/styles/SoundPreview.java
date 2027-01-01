package de.gedxnken.styles;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;

import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;

import net.minecraft.client.sound.OggAudioStream;

/** Spielt einen Sound direkt aus einem Pack ab, ohne dass es aktiv sein muss. */
final class SoundPreview {
	private static final int MAX_SECONDS = 12;
	private static Clip playing;

	private SoundPreview() {
	}

	static void play(PackLibrary.Subject subject, PackLibrary.Pack pack) {
		PackLibrary.IO.execute(() -> {
			stopNow();

			try {
				for (String path : subject.paths()) {
					byte[] data = PackLibrary.read(pack, path);

					if (data != null) {
						start(data);
						return;
					}
				}
			} catch (IOException | LineUnavailableException | RuntimeException | LinkageError e) {
				GedxnkenStyles.LOGGER.warn("Sound nicht abgespielt", e);
			}
		});
	}

	static void stop() {
		PackLibrary.IO.execute(SoundPreview::stopNow);
	}

	private static void stopNow() {
		if (playing != null) {
			playing.close();
			playing = null;
		}
	}

	private static void start(byte[] ogg) throws IOException, LineUnavailableException {
		try (OggAudioStream stream = new OggAudioStream(new ByteArrayInputStream(ogg))) {
			// Musik kann mehrere Minuten lang sein, der Anfang reicht.
			int limit = (int) (stream.getFormat().getFrameRate() * stream.getFormat().getFrameSize()) * MAX_SECONDS;
			ByteBuffer buffer = stream.read(limit);
			byte[] samples = new byte[buffer.remaining()];
			buffer.get(samples);
			Clip clip = AudioSystem.getClip();
			clip.open(stream.getFormat(), samples, 0, samples.length);

			if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
				((FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN)).setValue(-9);
			}

			clip.start();
			playing = clip;
		}
	}
}
