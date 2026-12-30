package dev.shatteredcitadels.client.render;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.Move;

public final class BossRenderState extends LivingEntityRenderState {
	public BossKind kind = BossKind.BASTION_COLOSSUS;
	public Move.@Nullable Pose pose;
	public int phase = 1;
	/** 0 to 1 while the attack is being announced. */
	public float windup;
	/** 0 to 1 in the moment it lands. */
	public float release;
	/** 1, and back to 0 at the end of the attack. */
	public float settle;
	public float collapse;
	/** Ticks since the attack began, and when it lands. */
	public float moveTime;
	public float moveWindup;
	public float flinch;
	/** 1 in the air, 0 on the ground, smoothed. */
	public float airborne;
	/** Speed along and across the direction the boss is facing. */
	public float forward;
	public float side;
	/** Turning speed. */
	public float lean;
}
