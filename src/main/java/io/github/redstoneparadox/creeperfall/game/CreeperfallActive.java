package io.github.redstoneparadox.creeperfall.game;

import io.github.redstoneparadox.creeperfall.Creeperfall;
import io.github.redstoneparadox.creeperfall.entity.CreeperfallCreeper;
import io.github.redstoneparadox.creeperfall.entity.CreeperfallGuardian;
import io.github.redstoneparadox.creeperfall.entity.CreeperfallOcelot;
import io.github.redstoneparadox.creeperfall.entity.CreeperfallSkeleton;
import io.github.redstoneparadox.creeperfall.game.config.CreeperfallConfig;
import io.github.redstoneparadox.creeperfall.game.map.CreeperfallMap;
import io.github.redstoneparadox.creeperfall.game.participant.CreeperfallParticipant;
import io.github.redstoneparadox.creeperfall.game.participant.ParticipantManager;
import io.github.redstoneparadox.creeperfall.game.shop.CreeperfallShop;
import io.github.redstoneparadox.creeperfall.game.spawning.CreeperfallCreeperSpawnLogic;
import io.github.redstoneparadox.creeperfall.game.spawning.CreeperfallPlayerSpawnLogic;
import io.github.redstoneparadox.creeperfall.game.util.EntityTracker;
import io.github.redstoneparadox.creeperfall.game.util.Timer;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.ChatFormatting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Explosion;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.map_templates.BlockBounds;
import xyz.nucleoid.plasmid.api.game.GameCloseReason;
import xyz.nucleoid.plasmid.api.game.GameSpace;
import xyz.nucleoid.plasmid.api.game.common.GlobalWidgets;
import xyz.nucleoid.plasmid.api.game.event.GameActivityEvents;
import xyz.nucleoid.plasmid.api.game.event.GamePlayerEvents;
import xyz.nucleoid.plasmid.api.game.player.JoinOffer;
import xyz.nucleoid.plasmid.api.game.player.PlayerSet;
import xyz.nucleoid.plasmid.api.game.rule.GameRuleType;
import xyz.nucleoid.plasmid.api.util.PlayerRef;
import xyz.nucleoid.plasmid.api.util.PlayerUtil;
import xyz.nucleoid.stimuli.event.DroppedItemsResult;
import xyz.nucleoid.stimuli.event.EventResult;
import xyz.nucleoid.stimuli.event.entity.EntityDeathEvent;
import xyz.nucleoid.stimuli.event.entity.EntityDropItemsEvent;
import xyz.nucleoid.stimuli.event.item.ItemUseEvent;
import xyz.nucleoid.stimuli.event.player.PlayerAttackEntityEvent;
import xyz.nucleoid.stimuli.event.player.PlayerDamageEvent;
import xyz.nucleoid.stimuli.event.player.PlayerDeathEvent;
import xyz.nucleoid.stimuli.event.projectile.ProjectileHitEvent;
import xyz.nucleoid.stimuli.event.world.ExplosionDetonatedEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public class CreeperfallActive {
    private final CreeperfallConfig config;

    public final GameSpace gameSpace;
    private final CreeperfallMap gameMap;
    private final RandomSource random = RandomSource.create();

    // TODO replace with ServerPlayerEntity if players are removed upon leaving
    private final EntityTracker tracker;
    private final CreeperfallPlayerSpawnLogic playerSpawnLogic;
    private final ParticipantManager participantManager;
    private final CreeperfallStageManager stageManager;
    private final CreeperfallWaveManager waveManager;
    private final CreeperfallWaveBar waveBar;
    private final ServerLevel level;

    private boolean finished = false;
    private boolean resultBroadcast = false;
    private int closeCountdown = 20 * 30;

    private CreeperfallActive(GameSpace gameSpace, ServerLevel level, CreeperfallMap map, GlobalWidgets widgets, CreeperfallConfig config, ParticipantManager participantManager) {
        this.gameSpace = gameSpace;
        this.level = level;
        this.config = config;
        this.gameMap = map;
		this.participantManager = participantManager;
		this.tracker = new EntityTracker();
        this.playerSpawnLogic = new CreeperfallPlayerSpawnLogic(level, map);

        // TODO: Grab block bounds from map region
        // TODO: Clean this up and get rid of the old logic, maybe even get rid of this class altogether
        int size = config.mapConfig.size;
        double radius = size / 2.0 - 0.5;
        int adjustmentConst = 0;

        if (size % 2 == 1) adjustmentConst = 1;

        double negativeBound = -radius - adjustmentConst;
        double positiveBound = radius + adjustmentConst;
        int y = map.spawn.getY() + config.creeperConfig.spawnHeight;
        BlockBounds bounds = new BlockBounds(
                new BlockPos((int) negativeBound, y, (int) negativeBound),
                new BlockPos((int) positiveBound, y, (int) positiveBound)
        );

        this.stageManager = new CreeperfallStageManager();
        this.waveManager = new CreeperfallWaveManager(
                gameSpace,
                this,
                level,
                6,
                config.creeperConfig.spawnDelaySeconds * 20,
                bounds,
                random
                );
        this.waveBar = new CreeperfallWaveBar(widgets);
    }

    public static void open(GameSpace gameSpace, ServerLevel level, CreeperfallMap map, CreeperfallConfig config, ParticipantManager participantManager) {
        gameSpace.setActivity(game -> {
            GlobalWidgets widgets = GlobalWidgets.addTo(game);
            CreeperfallActive active = new CreeperfallActive(gameSpace, level, map, widgets, config, participantManager);

            game.setRule(GameRuleType.CRAFTING, EventResult.DENY);
            game.setRule(GameRuleType.PORTALS, EventResult.DENY);
            game.setRule(GameRuleType.PVP, EventResult.DENY);
            game.setRule(GameRuleType.HUNGER, EventResult.DENY);
            game.setRule(GameRuleType.FALL_DAMAGE, EventResult.DENY);
            game.setRule(GameRuleType.BLOCK_DROPS, EventResult.DENY);
            game.setRule(GameRuleType.THROW_ITEMS, EventResult.DENY);
            game.setRule(GameRuleType.UNSTABLE_TNT, EventResult.DENY);
            game.setRule(GameRuleType.BREAK_BLOCKS, EventResult.DENY);

            game.listen(GameActivityEvents.ENABLE, active::onOpen);
            game.listen(GameActivityEvents.DISABLE, active::onClose);
            game.listen(GameActivityEvents.STATE_UPDATE, state -> state.canPlay(false));

            game.listen(GameActivityEvents.TICK, active::tick);
            game.listen(ExplosionDetonatedEvent.EVENT, active::onExplosion);
            game.listen(EntityDeathEvent.EVENT, active::onEntityDeath);
            game.listen(EntityDropItemsEvent.EVENT, active::onDropLoot);
            game.listen(ItemUseEvent.EVENT, active::onUseItem);

            game.listen(ProjectileHitEvent.ENTITY, active::onEntityHit);
        });
    }

    public void announceStage(int stage) {
        PlayerSet players = gameSpace.getPlayers();
        players.showTitle(Component.translatable("game.creeperfall.stage", stage), 5, 40, 5);
    }

    public void spawnGuardian() {
        CreeperfallGuardian entity = new CreeperfallGuardian(this.level);

        entity.setPermanentlyInvulnerable(true);
        spawnEntity(entity, 0.5, 68, 0.5, EntitySpawnReason.SPAWN_ITEM_USE);
    }

    public void spawnOcelot() {
        CreeperfallOcelot entity = new CreeperfallOcelot(tracker, this.level);

        entity.setPermanentlyInvulnerable(true);
        spawnEntity(entity, 0.5, 65, 0.5, EntitySpawnReason.SPAWN_ITEM_USE);
    }

    public void spawnSkeleton() {
        CreeperfallSkeleton entity = new CreeperfallSkeleton(this.level);

        spawnEntity(entity, 0.5, 65, 0.5, EntitySpawnReason.SPAWN_ITEM_USE);
    }

    public void spawnEntity(Entity entity, double x, double y, double z, EntitySpawnReason spawnReason) {

        if (this.level != entity.level()) {
            Creeperfall.LOGGER.error("Attempted to add an entity to Creeperfall's gamespace that was not in the correct ServerWorld.");
            return;
        }

        Objects.requireNonNull(entity).setPosRaw(x, y, z);
        entity.absSnapTo(x, y, z);
        entity.setDeltaMovement(Vec3.ZERO);

        entity.xo = x;
        entity.yo = y;
        entity.zo = z;

        if (entity instanceof Mob) {
            ((Mob) entity).finalizeSpawn(level, level.getCurrentDifficultyAt(new BlockPos(0, 0, 0)), spawnReason, null);
        }

        level.addFreshEntity(entity);
        tracker.add(entity);
    }

    private void onOpen() {
        this.stageManager.onOpen(this.level.getGameTime(), this.config);
    }

    private void onClose() {

    }

    private EventResult onEntityHit(Projectile entity, EntityHitResult hitResult) {
        if (!(hitResult.getEntity() instanceof Creeper)) return EventResult.DENY;
        return EventResult.PASS;
    }

    private void tick() {
        tracker.clean(); // TODO: Figure out a better way to do this
        int remaining = participantManager.tick();
        boolean noPlayers = remaining == 0;

        if (!noPlayers && !finished) {
            finished = waveManager.tick();
            waveManager.updateWaveBar(waveBar);
        }

        if (!finished) {
            finished = noPlayers;
        } else {
            this.broadcastResult();

            if (closeCountdown > 0) {
                closeCountdown -= 1;
            } else {
                this.gameSpace.close(GameCloseReason.FINISHED);
            }
        }
    }

    private EventResult onExplosion(Explosion explosion, List<BlockPos> blockPos) {
        blockPos.clear();

        return EventResult.PASS;
    }

    @Deprecated
    private EventResult onEntityDeath(LivingEntity entity, DamageSource source) {
        if (entity instanceof Creeper) {
            @Nullable Entity sourceEntity = source.getDirectEntity();
            @Nullable ServerPlayer player = null;

            if (sourceEntity instanceof ServerPlayer && this.level.getEntity(sourceEntity.getId()) != null) {
                player = (ServerPlayer) sourceEntity;
            }
            else if (sourceEntity instanceof Arrow) {
                Entity owner = ((Arrow)sourceEntity).getOwner();

                if (owner instanceof ServerPlayer && this.level.getEntity(sourceEntity.getId()) != null) {
                    player = (ServerPlayer) owner;
                }
            }

            // TODO: Handle loot in ParticipantManager
            if (player != null) {
                int maxEmeralds = config.emeraldRewardCount.max().orElse(1024);
                int minEmeralds = config.emeraldRewardCount.min().orElse(0);
                int emeralds = (random.nextInt(maxEmeralds - minEmeralds) + 1) + minEmeralds;
                player.addItem(new ItemStack(Items.EMERALD, emeralds));
                PlayerUtil.playSoundToPlayer(player, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.MASTER, 1.0f, 1.0f);
            }

            waveManager.onCreeperDeath();
        }

        return EventResult.PASS;
    }

    private DroppedItemsResult onDropLoot(LivingEntity dropper, List<ItemStack> loot) {
        loot.clear();
        return DroppedItemsResult.pass(loot);
    }

    @Deprecated
    private InteractionResult onUseItem(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (stack.getItem() == Items.COMPASS) {
            var participants = participantManager.getParticipants();
            CreeperfallShop.create(participants.get(PlayerRef.of(player)), this, config.shopConfig);
            return InteractionResult.SUCCESS_SERVER;
        }

        return InteractionResult.PASS;
    }

    private void broadcastResult() {
        if (resultBroadcast) return;

        resultBroadcast = true;
        Component message = Component.translatable("game.creeperfall.end.success.all");
        SoundEvent sound = SoundEvents.VILLAGER_CELEBRATE;

        if (participantManager.hasPlayerDied()) {
            // TODO: Get participants from ParticipantManager
            var participants = participantManager.getParticipants();
            if (!participants.isEmpty()) {
                List<CreeperfallParticipant> survivorsList = new ArrayList<>(participants.values());

                if (survivorsList.size() == 1) {
                    ServerPlayer playerEntity = survivorsList.get(0).getPlayer().getEntity(level);
                    assert playerEntity != null;
                    message = Component.translatable("game.creeperfall.end.success.one", playerEntity.getDisplayName().copy());
                }
                else if (survivorsList.size() == 2) {
                    ServerPlayer playerEntityOne = survivorsList.get(0).getPlayer().getEntity(level);
                    ServerPlayer playerEntityTwo = survivorsList.get(1).getPlayer().getEntity(level);
                    assert playerEntityOne != null;
                    assert playerEntityTwo != null;
                    message = Component.translatable("game.creeperfall.end.success.multiple", playerEntityOne.getDisplayName().copy(), playerEntityTwo.getDisplayName().copy());
                }
                else {
                    List<CreeperfallParticipant> firstSurvivorsList = survivorsList.subList(0, survivorsList.size() - 1);
                    MutableComponent survivorsText = Component.empty();

                    for (CreeperfallParticipant survivor: firstSurvivorsList) {
                        ServerPlayer playerEntity = survivor.getPlayer().getEntity(level);
                        assert playerEntity != null;
                        survivorsText.append(playerEntity.getDisplayName().copy());
                        survivorsText.append(", ");
                    }

                    ServerPlayer playerEntityLast = survivorsList.get(survivorsList.size() - 1).getPlayer().getEntity(level);
                    assert playerEntityLast != null;
                    message = Component.translatable("game.creeperfall.end.success.multiple", survivorsText, playerEntityLast.getDisplayName().copy());
                }
            } else {
                message = Component.translatable("game.creeperfall.end.fail").withStyle(ChatFormatting.RED);
                sound = SoundEvents.VILLAGER_NO;
            }
        }

        PlayerSet players = this.gameSpace.getPlayers();
        players.sendMessage(message);
        players.playSound(sound);
    }
}
