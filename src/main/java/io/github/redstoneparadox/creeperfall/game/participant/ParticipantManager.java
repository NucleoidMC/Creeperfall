package io.github.redstoneparadox.creeperfall.game.participant;

import io.github.redstoneparadox.creeperfall.game.config.CreeperfallConfig;
import io.github.redstoneparadox.creeperfall.game.map.CreeperfallMap;
import io.github.redstoneparadox.creeperfall.game.spawning.CreeperfallPlayerSpawnLogic;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import xyz.nucleoid.plasmid.api.game.GameActivity;
import xyz.nucleoid.plasmid.api.game.GameSpace;
import xyz.nucleoid.plasmid.api.game.event.GamePlayerEvents;
import xyz.nucleoid.plasmid.api.game.player.JoinOffer;
import xyz.nucleoid.plasmid.api.game.player.PlayerSet;
import xyz.nucleoid.plasmid.api.util.PlayerRef;
import xyz.nucleoid.stimuli.event.EventResult;
import xyz.nucleoid.stimuli.event.player.PlayerDeathEvent;

public class ParticipantManager {
	private final Object2ObjectMap<PlayerRef, CreeperfallParticipant> participants = new Object2ObjectOpenHashMap<>();
	private final int arrowReplenishTime;
	private int arrowReplenishCountdown;
	private boolean started = false;
	private boolean finished = false;
	private boolean hasPlayerDied;
	// TODO: Merge CreeperfallPlayerSpawnLogic into this class
	private final ServerLevel level;
	private final CreeperfallMap map;
	private final GameSpace gameSpace;
	private final CreeperfallPlayerSpawnLogic spawnLogic;

	public ParticipantManager(CreeperfallConfig config, ServerLevel level, CreeperfallMap map, GameSpace gameSpace) {
		arrowReplenishTime = config.arrowReplenishTimeSeconds * 20;
		arrowReplenishCountdown = arrowReplenishTime;
		this.level = level;
		this.map = map;
		this.gameSpace = gameSpace;
		spawnLogic = new CreeperfallPlayerSpawnLogic(level, map);
	}

	public void startGame() {
		started = true;
	}

	public int tick() {
		if (started) {
			arrowReplenishCountdown -= 1;

			if (arrowReplenishCountdown <= 0) {
				for (CreeperfallParticipant participant: participants.values()) {
					participant.replenishArrows();
				}

				arrowReplenishCountdown = arrowReplenishTime;
			}
		}

		return participants.size();
	}

	public void finish() {
		finished = true;
	}

	public void listen(GameActivity game) {
		game.listen(PlayerDeathEvent.EVENT, this::onPlayerDeath);
		game.listen(GamePlayerEvents.OFFER, JoinOffer::accept);
		game.listen(GamePlayerEvents.ACCEPT, offer -> offer.teleport(level, Vec3.atBottomCenterOf(map.spawn)));
		game.listen(GamePlayerEvents.ADD, this::spawnPlayer);
	}

	private EventResult onPlayerDeath(ServerPlayer player, DamageSource source) {
		if (started && !finished) {
			this.participants.remove(PlayerRef.of(player));
			this.spawnPlayer(player);

			PlayerSet players = this.gameSpace.getPlayers();
			hasPlayerDied = true;

			players.sendMessage(source.getLocalizedDeathMessage(player));
		} else {
			player.setHealth(20.0f);
			this.spawnPlayer(player);
		}

		return EventResult.DENY;
	}

	private void spawnPlayer(ServerPlayer player) {
		this.spawnLogic.resetPlayer(player, this.gameSpace.getPlayers().participants().contains(player) ? GameType.ADVENTURE : GameType.SPECTATOR, true);
		this.spawnLogic.spawnPlayer(player);
	}
}
