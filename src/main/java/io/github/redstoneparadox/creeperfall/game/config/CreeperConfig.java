package io.github.redstoneparadox.creeperfall.game.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class CreeperConfig {
	public static final Codec<CreeperConfig> CODEC = RecordCodecBuilder.create(
			instance -> instance.group(
					Codec.INT.fieldOf("waves").forGetter(config -> config.waves),
					Codec.INT.fieldOf("creepers_per_wave").forGetter(config -> config.creepersPerWave),
					Codec.INT.fieldOf("spawn_delay_seconds").forGetter(config -> config.spawnDelaySeconds),
					Codec.INT.fieldOf("spawn_height").forGetter(config -> config.spawnHeight)
			).apply(instance, CreeperConfig::new)
	);

	public final int waves;
	public final int creepersPerWave;
	public final int spawnDelaySeconds;
	@Deprecated()
	public final int spawnHeight;

	public CreeperConfig(int waves, int creepersPerWave, int spawnDelaySeconds, int spawnHeight) {
		this.waves = waves;
		this.creepersPerWave = creepersPerWave;
		this.spawnDelaySeconds = spawnDelaySeconds;
		this.spawnHeight = spawnHeight;
	}
}
