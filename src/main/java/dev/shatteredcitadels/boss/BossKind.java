package dev.shatteredcitadels.boss;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.BossEvent;

public enum BossKind implements StringRepresentable {
	BASTION_COLOSSUS("bastion_colossus", true, false, 3.2F, 5.6F, 1.55F, 450, BossEvent.BossBarColor.GREEN),
	CALDERA_FORGEMASTER("caldera_forgemaster", true, false, 3.0F, 5.4F, 1.5F, 500, BossEvent.BossBarColor.RED),
	STORM_HERALD("storm_herald", true, true, 1.8F, 4.6F, 1.5F, 420, BossEvent.BossBarColor.BLUE),
	ABYSSAL_MONOLITH("abyssal_monolith", true, true, 2.8F, 5.4F, 1.6F, 650, BossEvent.BossBarColor.PURPLE),
	/** The hidden extra boss. */
	WORLD_SHATTERER("world_shatterer", false, false, 3.6F, 6.8F, 1.8F, 1200, BossEvent.BossBarColor.YELLOW);

	private final String id;
	public final boolean gatekeeper;
	public final boolean flying;
	public final float width;
	public final float height;
	/** Model scale. */
	public final float scale;
	public final double defaultHealth;
	public final BossEvent.BossBarColor barColor;

	BossKind(String id, boolean gatekeeper, boolean flying, float width, float height, float scale, double defaultHealth, BossEvent.BossBarColor barColor) {
		this.id = id;
		this.gatekeeper = gatekeeper;
		this.flying = flying;
		this.width = width;
		this.height = height;
		this.scale = scale;
		this.defaultHealth = defaultHealth;
		this.barColor = barColor;
	}

	public String id() {
		return id;
	}

	@Override
	public String getSerializedName() {
		return id;
	}

	public Component displayName() {
		return Component.translatable("entity.shatteredcitadels." + id);
	}

	/** Name of the place, not of the boss. */
	public Component citadelName() {
		return Component.translatable("citadel.shatteredcitadels." + id);
	}

	public static @Nullable BossKind byId(String id) {
		for (BossKind kind : values()) {
			if (kind.id.equals(id)) {
				return kind;
			}
		}

		return null;
	}
}
