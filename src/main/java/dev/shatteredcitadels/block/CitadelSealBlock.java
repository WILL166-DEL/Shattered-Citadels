package dev.shatteredcitadels.block;

import com.mojang.serialization.MapCodec;
import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.registry.ModBlocks;

/** The heart of an arena. It calls its boss when a survival player comes close and remembers whether that boss was beaten. */
public class CitadelSealBlock extends BaseEntityBlock {
	public enum State implements StringRepresentable {
		DORMANT("dormant"), ACTIVE("active"), CLEARED("cleared");

		private final String id;

		State(String id) {
			this.id = id;
		}

		@Override
		public String getSerializedName() {
			return id;
		}
	}

	public static final EnumProperty<BossKind> BOSS = EnumProperty.create("boss", BossKind.class);
	public static final EnumProperty<State> STATE = EnumProperty.create("state", State.class);

	public CitadelSealBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BOSS, BossKind.BASTION_COLOSSUS).setValue(STATE, State.DORMANT));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return simpleCodec(CitadelSealBlock::new);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BOSS, STATE);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CitadelSealBlockEntity(pos, state);
	}

	/** An Eye of Ender wakes a beaten boss again. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(Items.ENDER_EYE) || state.getValue(STATE) != State.CLEARED) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}

		if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof CitadelSealBlockEntity seal) {
			stack.consume(1, player);
			seal.rematch();
			serverPlayer.sendOverlayMessage(Component.translatable("message.shatteredcitadels.rematch", state.getValue(BOSS).displayName()));
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.SEAL_ENTITY, CitadelSealBlockEntity::serverTick);
	}
}
