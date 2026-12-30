package dev.shatteredcitadels.mixin;

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.world.level.dimension.end.DragonRespawnStage;
import net.minecraft.world.level.dimension.end.EnderDragonFight;

@Mixin(EnderDragonFight.class)
public interface EnderDragonFightAccessor {
	@Accessor("dragonUUID")
	void shatteredcitadels$setDragonUuid(@Nullable UUID uuid);

	@Accessor("dragonKilled")
	boolean shatteredcitadels$isDragonKilled();

	@Accessor("dragonKilled")
	void shatteredcitadels$setDragonKilled(boolean killed);

	@Accessor("needsStateScanning")
	boolean shatteredcitadels$needsStateScanning();

	@Accessor("respawnStage")
	@Nullable DragonRespawnStage shatteredcitadels$respawnStage();

	@Invoker("isArenaLoaded")
	boolean shatteredcitadels$isArenaLoaded();

	@Invoker("spawnExitPortal")
	void shatteredcitadels$spawnExitPortal(boolean active);
}
