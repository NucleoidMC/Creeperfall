package io.github.redstoneparadox.creeperfall.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.github.redstoneparadox.creeperfall.game.config.VariantConfig;

import java.util.Locale;

public enum CreeperVariant {
	REGULAR,
	CHARGED;

	public static final Codec<CreeperVariant> CODEC = Codec.STRING.comapFlatMap(
			name -> {
				try {
					return DataResult.success(CreeperVariant.valueOf(name.toUpperCase(Locale.ROOT)));
				} catch (IllegalArgumentException exception) {
					return DataResult.error(() -> "Unknown creeper variant '" + name + "'.");
				}
			},
			variant -> variant.name().toLowerCase(Locale.ROOT)
	);
}
