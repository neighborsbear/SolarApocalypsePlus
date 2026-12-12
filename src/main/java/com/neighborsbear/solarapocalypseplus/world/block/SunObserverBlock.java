package com.neighborsbear.solarapocalypseplus.world.block;

import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.world.block.entity.SunObserverBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 태양 관측기 (엔딩 장치, 22-2). 해 뜰 때부터 질 때까지 태양을 추적해 태양 좌표를 만든다.
 * 재료는 손에 들고 오른쪽 클릭으로 넣고, 빈손 오른쪽 클릭은 결과물을 받거나 상태를 본다.
 * 웅크리고 빈손 오른쪽 클릭은 넣은 재료를 꺼낸다. 동작은 SunObserverBlockEntity.
 * 레거시 측정기처럼 하늘빛을 그대로 통과시킨다. 타거나 녹지 않게 heat/not_derived · heat/not_flammable 태그에 넣는다.
 */
public class SunObserverBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 15.0, 15.0);

    public SunObserverBlock() {
        super(Properties.of()
                .mapColor(MapColor.METAL)
                .sound(SoundType.METAL)
                .strength(10.0f, 1200.0f)
                .requiresCorrectToolForDrops()
                .noOcclusion()
                .isRedstoneConductor((state, level, pos) -> false)
                .pushReaction(PushReaction.BLOCK));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SunObserverBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, ModBlockEntities.SUN_OBSERVER.get(), SunObserverBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof SunObserverBlockEntity observer) {
            return observer.use(player, hand);
        }
        return InteractionResult.PASS;
    }

    /** 부서지면 넣은 재료와 결과물을 떨어뜨린다. 측정 기록은 사라진다. */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SunObserverBlockEntity observer) {
            observer.dropContents();
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
