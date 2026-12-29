package io.github.redstoneparadox.creeperfall.game;

import io.github.redstoneparadox.creeperfall.game.config.CreeperfallConfig;
import io.github.redstoneparadox.creeperfall.game.map.CreeperfallMap;
import io.github.redstoneparadox.creeperfall.game.map.CreeperfallMapGenerator;
import io.github.redstoneparadox.creeperfall.game.participant.ParticipantManager;
import io.github.redstoneparadox.creeperfall.game.spawning.CreeperfallPlayerSpawnLogic;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Items;
import net.minecraft.network.protocol.game.ClientboundOpenBookPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import xyz.nucleoid.fantasy.RuntimeLevelConfig;
import xyz.nucleoid.plasmid.api.game.GameOpenContext;
import xyz.nucleoid.plasmid.api.game.GameOpenProcedure;
import xyz.nucleoid.plasmid.api.game.GameResult;
import xyz.nucleoid.plasmid.api.game.GameSpace;
import xyz.nucleoid.plasmid.api.game.common.GameWaitingLobby;
import xyz.nucleoid.plasmid.api.game.event.GameActivityEvents;
import xyz.nucleoid.plasmid.api.game.event.GamePlayerEvents;
import xyz.nucleoid.plasmid.api.game.player.JoinOffer;
import xyz.nucleoid.stimuli.event.EventResult;
import xyz.nucleoid.stimuli.event.item.ItemUseEvent;
import xyz.nucleoid.stimuli.event.player.PlayerDeathEvent;

public class CreeperfallWaiting {
    private final GameSpace gameSpace;
    private final CreeperfallMap map;
    private final CreeperfallConfig config;
    private final ServerLevel level;
    private final ParticipantManager participantManager;

    private CreeperfallWaiting(GameSpace gameSpace, ServerLevel level, CreeperfallMap map, CreeperfallConfig config) {
        this.gameSpace = gameSpace;
        this.level = level;
        this.map = map;
        this.config = config;
        this.participantManager = new ParticipantManager(config, level, map, gameSpace);
    }

    public static GameOpenProcedure open(GameOpenContext<CreeperfallConfig> context) {
        CreeperfallConfig config = context.config();
        CreeperfallMapGenerator generator = new CreeperfallMapGenerator(config.mapConfig);
        CreeperfallMap map = generator.build();

        RuntimeLevelConfig levelConfig = new RuntimeLevelConfig()
                .setGenerator(map.asGenerator(context.server()))
                .setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, false);

        return context.openWithLevel(levelConfig, (activity, level) -> {
            CreeperfallWaiting waiting = new CreeperfallWaiting(activity.getGameSpace(), level, map, context.config());

            GameWaitingLobby.addTo(activity, config.playerConfig);
            activity.listen(GameActivityEvents.REQUEST_START, waiting::requestStart);
            activity.listen(ItemUseEvent.EVENT, waiting::onItemUse);

            waiting.participantManager.listen(activity);
        });
    }

    private GameResult requestStart() {
        CreeperfallActive.open(this.gameSpace, this.level, this.map, this.config, this.participantManager);
        return GameResult.ok();
    }

    private InteractionResult onItemUse(ServerPlayer player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (stack.is(Items.WRITTEN_BOOK)) {
            //player.currentScreenHandler.sendContentUpdates();
            player.connection.send(new ClientboundOpenBookPacket(hand));
        }

        return InteractionResult.SUCCESS_SERVER;
    }
}
