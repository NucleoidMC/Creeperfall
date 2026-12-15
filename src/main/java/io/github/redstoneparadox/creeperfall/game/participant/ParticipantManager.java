package io.github.redstoneparadox.creeperfall.game.participant;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import xyz.nucleoid.plasmid.api.util.PlayerRef;

public class ParticipantManager {
	private final Object2ObjectMap<PlayerRef, CreeperfallParticipant> participants = new Object2ObjectOpenHashMap<>();
	private boolean started = false;

	public void startGame() {
		started = true;
	}

	public int tick() {
		return participants.size();
	}
}
