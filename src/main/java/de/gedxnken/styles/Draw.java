package de.gedxnken.styles;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

/**
 * Render-Ebenen der Mod. Alle Eckpunkte sind relativ zur Kamera. Die Shader sind die ohne Nebel,
 * damit Himmel und Neon auf jede Entfernung gleich hell bleiben.
 */
final class Draw {
	private static final VertexFormat.DrawMode QUADS = Enum.valueOf(VertexFormat.DrawMode.class, "QUADS");
	private static final BlendFunction ADD = new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE);
	private static final BlendFunction MIX = new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA);

	private static final RenderPipeline BACKGROUND = textured("background")
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).build();
	private static final RenderPipeline REFLECTION = textured("reflection").withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build();

	/** Leuchtende Flächen, hell auf hell addiert. */
	static final RenderLayer GLOW = RenderLayer.of("gedxnkenstyles_glow", RenderSetup.builder(
			colored("glow").withBlend(ADD).withDepthWrite(false)
					.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build()).build());
	/** Wie GLOW, aber hinter der gesamten Landschaft. */
	static final RenderLayer SKY_GLOW = RenderLayer.of("gedxnkenstyles_sky_glow", RenderSetup.builder(
			colored("sky_glow").withBlend(ADD).withDepthWrite(false)
					.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).build()).build());
	/** Feste Farben hinter der gesamten Landschaft. */
	static final RenderLayer SKY_SOLID = RenderLayer.of("gedxnkenstyles_sky_solid", RenderSetup.builder(
			colored("sky_solid").withBlend(MIX).withDepthWrite(false)
					.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).build()).build());
	/** Feste farbige Flächen. */
	static final RenderLayer SOLID = RenderLayer.of("gedxnkenstyles_solid", RenderSetup.builder(
			colored("solid").withBlend(MIX).withDepthWrite(true)
					.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build()).build());

	/** Durchscheinende Flächen und Linien, hinter denen man weiter alles sieht. */
	static final RenderLayer FLAT = RenderLayer.of("gedxnkenstyles_flat", RenderSetup.builder(
			colored("flat").withBlend(MIX).withDepthWrite(false)
					.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build()).build());

	private static final Identifier WINGS = Identifier.of("gedxnkenstyles", "textures/wings.png");
	/** Flügel mit gemalten Federn und Materialien. */
	static final RenderLayer WING = layer("wing", textured("wing").withDepthWrite(true)
			.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build(), WINGS, false);
	static final RenderLayer WING_GLOW = layer("wing_glow", textured("wing_glow").withBlend(ADD)
			.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build(), WINGS, false);

	private Draw() {
	}

	private static RenderPipeline.Builder colored(String name) {
		return RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
				.withLocation(Identifier.of("gedxnkenstyles", "pipeline/" + name))
				.withVertexFormat(VertexFormats.POSITION_COLOR, QUADS)
				.withCull(false);
	}

	private static RenderPipeline.Builder textured(String name) {
		return RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
				.withLocation(Identifier.of("gedxnkenstyles", "pipeline/" + name))
				.withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, QUADS)
				.withBlend(MIX)
				.withDepthWrite(false)
				.withCull(false);
	}

	/** Bild hinter der gesamten Landschaft. */
	static RenderLayer background(String name, Identifier texture, boolean repeat) {
		return layer(name, BACKGROUND, texture, repeat);
	}

	static RenderLayer reflection(String name, Identifier texture) {
		return layer(name, REFLECTION, texture, true);
	}

	private static RenderLayer layer(String name, RenderPipeline pipeline, Identifier texture, boolean repeat) {
		Supplier<GpuSampler> sampler = () -> repeat
				? RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR)
				: RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
		return RenderLayer.of("gedxnkenstyles_" + name,
				RenderSetup.builder(pipeline).texture("Sampler0", texture, sampler).build());
	}

	/** Zeichnet farbige Flächen ohne Bild. */
	static void paint(RenderLayer layer, Consumer<Mesh> mesh) {
		draw(layer, buffer -> mesh.accept((x, y, z, argb) -> buffer.vertex(x, y, z).color(argb)));
	}

	/** Zeichnet Flächen mit Bild. */
	static void paintTextured(RenderLayer layer, Consumer<Mesh> mesh) {
		draw(layer, buffer -> mesh.accept(new Mesh() {
			@Override
			public void add(float x, float y, float z, int argb) {
				add(x, y, z, argb, 0, 0);
			}

			@Override
			public void add(float x, float y, float z, int argb, float u, float v) {
				buffer.vertex(x, y, z).texture(u, v).color(argb);
			}
		}));
	}

	private static final RenderPipeline SKIN = textured("ghost").withDepthWrite(true)
			.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build();
	private static final Map<Identifier, RenderLayer> SKINS = new HashMap<>();

	/** Ebene mit dem Skin eines Spielers. */
	static RenderLayer skin(Identifier texture) {
		if (SKINS.size() > 200) {
			SKINS.clear();
		}

		return SKINS.computeIfAbsent(texture, id -> RenderLayer.of("gedxnkenstyles_ghost", RenderSetup.builder(SKIN)
				.texture("Sampler0", id, () -> RenderSystem.getSamplerCache().get(FilterMode.NEAREST)).build()));
	}

	static void draw(RenderLayer layer, Consumer<BufferBuilder> mesh) {
		BufferBuilder buffer = Tessellator.getInstance().begin(layer.getDrawMode(), layer.getVertexFormat());
		mesh.accept(buffer);
		BuiltBuffer built = buffer.endNullable();

		if (built != null) {
			layer.draw(built);
		}
	}
}
