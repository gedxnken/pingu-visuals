package de.gedxnken.styles;

import java.util.ArrayDeque;
import java.util.Deque;

import net.minecraft.util.math.Vec3d;

/** Was sich eine Figur von Bild zu Bild merkt, für jeden Spieler einzeln. */
final class Motion {
	/** Flügel: wie weit offen, wie kräftig und wo im Schlag. */
	double open = 0.8;
	double power;
	double phase;
	long wingFrame;
	WingBuilder built;
	WingModels.Model builtModel;

	/** Verwandlung: 0 am Boden bis 1 in der Luft. */
	double air;
	long airFrame;

	final Deque<Visuals.TrailPoint> trail = new ArrayDeque<>();
	private Vec3d before;
	/** Weg im letzten Tick. Für andere Spieler kennt das Spiel kein Tempo. */
	Vec3d velocity = new Vec3d(0, 0, 0);

	void tick(Vec3d pos, long now) {
		velocity = before == null || before.distanceTo(pos) > 8 ? new Vec3d(0, 0, 0) : new Vec3d(pos.x - before.x, pos.y - before.y, pos.z - before.z);

		// Nach einem Teleport nicht quer durch die Welt ziehen.
		if (!trail.isEmpty() && trail.getLast().pos().distanceTo(pos) > 8) {
			trail.clear();
		}

		trail.removeIf(point -> now - point.time() > Visuals.trailMs());
		trail.add(new Visuals.TrailPoint(pos, now));
		before = pos;
	}
}
