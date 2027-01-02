package io.github.redstoneparadox.creeperfall.game.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.redstoneparadox.creeperfall.game.CreeperVariant;

public class VariantConfig {
	public static final Codec<VariantConfig> CODEC = RecordCodecBuilder.create(
			instance -> instance.group(
					CreeperVariant.CODEC.fieldOf("variant").forGetter(config -> config.variant),
					Codec.INT.fieldOf("weight").forGetter(config -> config.weight)
			).apply(instance, VariantConfig::new)
	);

	public final CreeperVariant variant;
	public final int weight;

	public VariantConfig(CreeperVariant variant, int weight) {
		this.variant = variant;
		this.weight = weight;
	}
}
