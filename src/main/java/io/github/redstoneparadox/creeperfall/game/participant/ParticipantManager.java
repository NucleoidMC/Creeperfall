package io.github.redstoneparadox.creeperfall.game.participant;

import io.github.redstoneparadox.creeperfall.Creeperfall;
import io.github.redstoneparadox.creeperfall.game.config.CreeperfallConfig;
import io.github.redstoneparadox.creeperfall.game.map.CreeperfallMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import java.util.Set;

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

	public ParticipantManager(CreeperfallConfig config, ServerLevel level, CreeperfallMap map, GameSpace gameSpace) {
		arrowReplenishTime = config.arrowReplenishTimeSeconds * 20;
		arrowReplenishCountdown = arrowReplenishTime;
		this.level = level;
		this.map = map;
		this.gameSpace = gameSpace;
		this.config = config;
	}

	public boolean hasStarted() {
		return started;
	}

	public void start() {
		started = true;

		for (CreeperfallParticipant participant: participants.values()) {
			var player = participant.getPlayerEntity();

			if (player != null) resetPlayer(player, player.gameMode());
			else Creeperfall.LOGGER.warn("Null player tied to participant in ParticipantManager#start().");

			participant.gameStarted = true;
		}

		replenishArrows();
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
				replenishArrows();

				arrowReplenishCountdown = arrowReplenishTime;
			}
		}

		return participants.size();
	}

	public void replenishArrows() {
		for (CreeperfallParticipant participant: participants.values()) {
			participant.replenishArrows();
		}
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
		Entity sourceEntity = source.getEntity();

		return sourceEntity instanceof Creeper ? EventResult.ALLOW : EventResult.DENY;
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
		resetPlayer(player, this.participants.containsKey(PlayerRef.of(player)) ? GameType.ADVENTURE : GameType.SPECTATOR);

		BlockPos pos = this.map.spawn;
		if (pos == null) {
			Creeperfall.LOGGER.error("Cannot spawn player! No spawn is defined in the map!");
			return;
		}

		float radius = 4.5f;
		float x = pos.getX() + Mth.nextFloat(player.getRandom(), -radius, radius);
		float z = pos.getZ() + Mth.nextFloat(player.getRandom(), -radius, radius);

		player.teleportTo(this.level, x, pos.getY(), z, Set.of(), 0.0F, 0.0F, false);
	}

	public void resetPlayer(ServerPlayer player, GameType gameMode) {
		player.setGameMode(gameMode);
		player.setDeltaMovement(Vec3.ZERO);
		player.fallDistance = 0.0f;
		player.containerMenu.setCarried(ItemStack.EMPTY);

		player.addEffect(new MobEffectInstance(
				MobEffects.NIGHT_VISION,
				20 * 60 * 60,
				1,
				true,
				false
		));

		if (gameMode != GameType.SPECTATOR && started && !finished) {
			ItemStack compassStack = new ItemStack(Items.COMPASS);

			compassStack.set(DataComponents.ITEM_NAME, Component.translatable("shop.creeperfall.title").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
			player.addItem(compassStack);

			ItemStack bowStack = new ItemStack(Items.BOW);
			bowStack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
			player.addItem(bowStack);
		}

		if (!started) {
            /*ItemStack bookStack = new ItemStack(Items.WRITTEN_BOOK);
            NbtCompound nbt = bookStack.getOrCreateNbt();
            NbtList pages = new NbtList();
            NbtCompound display = new NbtCompound();
            NbtList lore = new NbtList();

            pages.add(
                    NbtString.of(
                            "{\"text\":\"\",\"extra\":[\"\",{\"text\":\"Creepers:\",\"bold\":true,\"italic\":true,\"color\":\"green\"},{\"text\":\"\\nCreepers periodically fall from the sky, shoot them down before they land or they will become invincible.\\n\\n\"},{\"text\":\"Shop:\",\"bold\":true,\"italic\":true,\"color\":\"aqua\"},{\"text\":\"\\nKilling Creepers gives you emeralds to spend in the shop.\"}]}"
                    )
            );
            pages.add(
                    NbtString.of(
                            "{\"text\":\"\", \"extra\":[\"\",{\"text\":\"Survive:\",\"bold\":true,\"italic\":true,\"color\":\"gold\"},{\"text\":\"\\nThe goal is to survive to the end of the game; your health does not regen so be careful!\"}]}"
                    )
            );

            lore.add(NbtString.of("How to play Creeperfall"));
            display.put("Lore", lore);
            nbt.put("pages", pages);
            nbt.putString("title", "How to Play");
            nbt.putString("author", "RedstoneParadox");

            player.giveItemStack(bookStack);*/
		}

		if (gameMode == GameType.SPECTATOR) {
			player.getInventory().clearContent();
		}
	}
}
