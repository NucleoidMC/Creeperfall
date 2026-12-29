package io.github.redstoneparadox.creeperfall.game;

import io.github.redstoneparadox.creeperfall.entity.CreeperfallCreeper;
import io.github.redstoneparadox.creeperfall.game.config.CreeperConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.Creeper;
import xyz.nucleoid.map_templates.BlockBounds;
import xyz.nucleoid.plasmid.api.game.GameSpace;

public final class CreeperfallWaveManager {
	private final GameSpace gameSpace;
	private final CreeperfallActive game;
	private final ServerLevel level;
	private final CreeperConfig config;
	private int totalCreepers = 1;
	private int creepersRemaining = totalCreepers;
	private int unspawnedCreepers = totalCreepers;
	private int currentWave = 1;
	private int countdownToNextSpawn = 0;
	private final BlockBounds spawningBounds;
	private final RandomSource random;

	public CreeperfallWaveManager(GameSpace gameSpace, CreeperfallActive game, ServerLevel level, CreeperConfig config, BlockBounds spawningBounds, RandomSource random) {
		this.gameSpace = gameSpace;
		this.game = game;
		this.level = level;
		this.config = config;
		this.spawningBounds = spawningBounds;
		this.random = random;
	}

	public boolean tick() {
		// All creepers have been spawned and killed
		if (unspawnedCreepers > 0) countdownToNextSpawn -= 1;

		int livingCreepers = creepersRemaining - unspawnedCreepers;
		int spawnDelay = config.spawnDelaySeconds * 20;

		if (creepersRemaining <= 0) {
			if (currentWave >= config.waves) return true;

			this.totalCreepers += config.creepersPerWave;
			this.creepersRemaining = totalCreepers;
			this.unspawnedCreepers = totalCreepers;
			countdownToNextSpawn = spawnDelay;
			currentWave += 1;
		} else if (unspawnedCreepers > 0 && countdownToNextSpawn <= 0 && livingCreepers < 5) {
			spawnCreeper();
			unspawnedCreepers -= 1;
			countdownToNextSpawn = spawnDelay;
		}

		return false;
	}

	// TODO: Should not need CreeperfallActive to have to call this.
	public void onCreeperDeath() {
		creepersRemaining -= 1;
	}

	public void updateWaveBar(CreeperfallWaveBar waveBar) {
		waveBar.update(currentWave, config.waves, creepersRemaining, totalCreepers);
	}

	private void spawnCreeper() {
		BlockPos min = this.spawningBounds.min();
		BlockPos max = this.spawningBounds.max();

		double x = random.nextIntBetweenInclusive(min.getX(), max.getX());
		double y = random.nextIntBetweenInclusive(min.getY(), max.getY());
		double z = random.nextIntBetweenInclusive(min.getZ(), max.getZ());

		Creeper creeper = new CreeperfallCreeper(this.level, 0.75, 0.02, 0.02);

		creeper.setHealth(0.5f);
		game.spawnEntity(creeper, x, y, z, EntitySpawnReason.MOB_SUMMONED);
	}
}
