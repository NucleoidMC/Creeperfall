package io.github.redstoneparadox.creeperfall.game.participant;

import io.github.redstoneparadox.creeperfall.game.config.CreeperfallConfig;
import io.github.redstoneparadox.creeperfall.game.map.CreeperfallMap;
import io.github.redstoneparadox.creeperfall.game.shop.CreeperfallShop;
import io.github.redstoneparadox.creeperfall.game.spawning.CreeperfallPlayerSpawnLogic;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import xyz.nucleoid.plasmid.api.game.GameActivity;
import xyz.nucleoid.plasmid.api.game.GameSpace;
import xyz.nucleoid.plasmid.api.game.event.GamePlayerEvents;
import xyz.nucleoid.plasmid.api.game.player.JoinOffer;
import xyz.nucleoid.plasmid.api.game.player.JoinOfferResult;
import xyz.nucleoid.plasmid.api.game.player.PlayerSet;
import xyz.nucleoid.plasmid.api.util.PlayerRef;
import xyz.nucleoid.stimuli.event.EventResult;
import xyz.nucleoid.stimuli.event.player.PlayerAttackEntityEvent;
import xyz.nucleoid.stimuli.event.player.PlayerDamageEvent;
import xyz.nucleoid.stimuli.event.player.PlayerDeathEvent;

import java.util.Map;

public class ParticipantManager {
	private final Map<PlayerRef, CreeperfallParticipant> participants = new Object2ObjectOpenHashMap<>();
	private final int arrowReplenishTime;
	private int arrowReplenishCountdown;
	private boolean started = false;
	private boolean finished = false;
	private boolean hasPlayerDied;
	// TODO: Merge CreeperfallPlayerSpawnLogic into this class
	private final ServerLevel level;
	private final CreeperfallMap map;
	private final GameSpace gameSpace;
	private final CreeperfallConfig config;
	private final CreeperfallPlayerSpawnLogic spawnLogic;

	public ParticipantManager(CreeperfallConfig config, ServerLevel level, CreeperfallMap map, GameSpace gameSpace) {
		arrowReplenishTime = config.arrowReplenishTimeSeconds * 20;
		arrowReplenishCountdown = arrowReplenishTime;
		this.level = level;
		this.map = map;
		this.gameSpace = gameSpace;
		this.config = config;
		spawnLogic = new CreeperfallPlayerSpawnLogic(level, map);
	}

	public void startGame() {
		started = true;
	}

	public void finish() {
		finished = true;
	}

	public boolean hasPlayerDied() {
		return hasPlayerDied;
	}

	public Map<PlayerRef, CreeperfallParticipant> getParticipants() {
		return participants;
	}

	public int tick() {
		if (started && !finished) {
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

	public void listen(GameActivity game) {
		game.listen(GamePlayerEvents.OFFER, this::acceptOffer);
		game.listen(GamePlayerEvents.ACCEPT, offer -> offer.teleport(level, Vec3.atBottomCenterOf(map.spawn)));
		game.listen(GamePlayerEvents.ADD, this::addPlayer);
		game.listen(GamePlayerEvents.REMOVE, this::removePlayer);
		game.listen(PlayerDamageEvent.EVENT, this::onPlayerDamage);
		game.listen(PlayerDeathEvent.EVENT, this::onPlayerDeath);
		game.listen(PlayerAttackEntityEvent.EVENT, this::onPlayerAttackEntity);
	}

	private JoinOfferResult acceptOffer(JoinOffer offer) {
		if (started) {
			return offer.acceptSpectators();
		}
		return offer.accept();
	}

	private void addPlayer(ServerPlayer player) {
		if (!started) {
			var ref = PlayerRef.of(player);
			var participant = new CreeperfallParticipant(ref, level, config);
			participants.put(ref, participant);
		}

		spawnPlayer(player);
	}

	private void removePlayer(ServerPlayer player) {
		participants.remove(PlayerRef.of(player));
	}

	private EventResult onPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
		return source.is(DamageTypes.EXPLOSION) && started && !finished ? EventResult.PASS : EventResult.DENY;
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

	private EventResult onPlayerAttackEntity(ServerPlayer attacker, InteractionHand hand, Entity attacked, EntityHitResult hitResult) {
		return attacked instanceof Creeper ? EventResult.PASS : EventResult.DENY;
	}

	private void spawnPlayer(ServerPlayer player) {
		this.spawnLogic.resetPlayer(player, this.gameSpace.getPlayers().participants().contains(player) ? GameType.ADVENTURE : GameType.SPECTATOR, true);
		this.spawnLogic.spawnPlayer(player);
	}
}
