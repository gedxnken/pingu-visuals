/** Nur was hier steht, wird gespeichert. So kann niemand den Server als Ablage für etwas anderes benutzen. */
const MODULES = ["morph", "minis", "wings", "elytraWings", "backbling", "aura", "halo", "trail", "orbs"];
const NUMBERS = ["morphModel", "miniModel", "miniPlace", "miniSide", "miniMove", "wingModel", "wingTips", "elytraModel", "elytraTips", "backblingModel", "auraModel"];
const PROPERTIES = ["size", "speed", "spread", "flap", "aura", "dust", "length"];

const whole = (value, low, high) => Number.isInteger(value) && value >= low && value <= high;

export function clean(data) {
	if (typeof data !== "object" || data === null || Array.isArray(data)) {
		return null;
	}

	const look = { on: MODULES.filter((module) => Array.isArray(data.on) && data.on.includes(module)), set: {}, colors: {}, tune: {} };

	for (const name of NUMBERS) {
		if (whole(data.set?.[name], 0, 200)) {
			look.set[name] = data.set[name];
		}
	}

	for (const module of MODULES) {
		// -1 ist der Regenbogen.
		if (whole(data.colors?.[module], -1, 0xffffff)) {
			look.colors[module] = data.colors[module];
		}

		for (const property of PROPERTIES) {
			const key = `${module}.${property}`;

			if (whole(data.tune?.[key], 0, 400)) {
				look.tune[key] = data.tune[key];
			}
		}
	}

	for (const name of ["head", "mini"]) {
		if (typeof data[name] === "string" && /^\w{2,16}$/.test(data[name])) {
			look[name] = data[name];
		}
	}

	return look;
}
