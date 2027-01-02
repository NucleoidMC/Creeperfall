package io.github.redstoneparadox.creeperfall.game.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

public class CreeperConfig {
	public static final Codec<CreeperConfig> CODEC = RecordCodecBuilder.create(
			instance -> instance.group(
					Codec.INT.fieldOf("waves").forGetter(config -> config.waves),
					Codec.INT.fieldOf("creepers_per_wave").forGetter(config -> config.creepersPerWave),
					Codec.INT.fieldOf("max_spawn_seconds").forGetter(config -> config.maxSpawnSeconds),
					Codec.INT.fieldOf("min_spawn_seconds").forGetter(config -> config.minSpawnSeconds),
					Codec.INT.fieldOf("min_spawn_count").forGetter(config -> config.minSpawnCount),
					Codec.INT.fieldOf("max_spawn_count").forGetter(config -> config.maxSpawnCount),
					Codec.list(VariantConfig.CODEC).fieldOf("variants").forGetter(config -> config.variants),
					Codec.INT.fieldOf("spawn_height").forGetter(config -> config.spawnHeight)
			).apply(instance, CreeperConfig::new)
	);

	public final int waves;
	public final int creepersPerWave;
	public final int maxSpawnSeconds;
	public final int minSpawnSeconds;
	public final int minSpawnCount;
	public final int maxSpawnCount;
	public final List<VariantConfig> variants;
	@Deprecated()
	public final int spawnHeight;

	public CreeperConfig(int waves, int creepersPerWave, int maxSpawnSeconds, int minSpawnSeconds, int minSpawnCount, int maxSpawnCount, List<VariantConfig> variants, int spawnHeight) {
		this.waves = waves;
		this.creepersPerWave = creepersPerWave;
		this.maxSpawnSeconds = maxSpawnSeconds;
		this.minSpawnSeconds = minSpawnSeconds;
		this.minSpawnCount = minSpawnCount;
		this.maxSpawnCount = maxSpawnCount;
		this.variants = variants;
		this.spawnHeight = spawnHeight;
	}
}
