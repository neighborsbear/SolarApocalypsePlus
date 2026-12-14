package com.neighborsbear.solarapocalypseplus.world.block.entity;

import com.neighborsbear.solarapocalypseplus.platform.MenuOpener;
import com.neighborsbear.solarapocalypseplus.platform.network.SapNetwork;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import com.neighborsbear.solarapocalypseplus.world.SapAdvancements;
import com.neighborsbear.solarapocalypseplus.world.item.SolarCellItem;
import com.neighborsbear.solarapocalypseplus.world.menu.StellarStabilizerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * 항성 안정화 장치 (22-5, 22-7). 전용 GUI의 칸에 태양 좌표·지구 좌표와 태양 전지를 넣으면 전지 에너지를 써서 충전하고,
 * chargeTime만큼 쌓이면 좌표를 쓰고 복원 상태를 켠다 (Apocalypse.setRestored). 충전 중에도 종말은 진행한다.
 * <p>
 * 에너지: 다 채우는 데 가득 찬 전지 requiredCells개 분량이 든다. 전지는 왼쪽 칸부터 쓰고, 1개만 있어도, 덜 찼어도
 * 든 만큼 충전한다. 다 쓴 전지는 칸에 남는다. 전지를 바꿔 끼우거나 좌표를 빼도 진행도는 남는다 (사용자 결정).
 * 전지 에너지가 하나도 없으면 진행도가 하루에 decayPerDay(기본 50%p)씩 줄어든다.
 * <p>
 * 오버월드(설정 excludedDimensions)가 아닌 모든 차원에서 작동한다 (사용자 결정: 네더·엔드 포함).
 * 시간은 오버월드의 dayTime 기준이라 침대·/time으로 건너뛴 시간도 쌓이고(줄어들고), 그만큼 전지도 쓴다.
 * 위로 쏘는 레이저 경로(신호기처럼 빛을 완전히 막는 블록, 기반암은 통과)가 막히면 충전도 감소도 멈춘다.
 * <p>
 * 칸: 0 태양 좌표 (태그 stabilizer/sun_coordinates, 이스터에그로 네더의 별도 됨), 1 지구 좌표, 2~ 태양 전지
 * (GUI에는 requiredCells칸만 보인다).
 */
public class StellarStabilizerBlockEntity extends BlockEntity implements EndingDevice, MenuProvider {
    private static final String KEY = "block.solarapocalypseplus.stellar_stabilizer.";
    private static final long TICKS_PER_MINUTE = 1200L;
    private static final int SUN = 0;
    private static final int EARTH = 1;
    private static final int FIRST_CELL = 2;
    private static final int SIZE = FIRST_CELL + StellarStabilizerMenu.MAX_CELLS;

    private static volatile Set<String> excludedDimensions = Set.of("minecraft:overworld");
    private static volatile int requiredCells = 4;
    private static volatile long chargeTime = 72000L;
    private static volatile int checkInterval = 20;
    private static volatile boolean needsOpenSky = true;
    private static volatile double decayPerDay = 0.5;
    private static final long DAY = 24000L;
    /** 실수 오차 여유: 완료 판정은 1틱 모자라도 된다. */
    private static final double COMPLETE_MARGIN = 1.0;
    /** 이보다 적은 전지 에너지는 0으로 본다 (실수 오차 찌꺼기). */
    private static final double ENERGY_EPSILON = 1.0e-6;
    /** 충전 중 신호기 소리 간격 (신호기와 같은 4초). */
    private static final int AMBIENT_INTERVAL = 80;
    /** 블록 이벤트: 복원 완료 연출 (클라이언트가 빔을 잠깐 두껍게 그린다). */
    public static final int EVENT_RESTORED = 1;

    private final Slots slots = new Slots();
    /** 쌓인 충전 시간(틱). 줄어들 수 있어 실수. */
    private double charged;
    /** 지난 검사 때의 오버월드 dayTime. -1 = 없음 (다음 검사가 기준만 잡는다). */
    private long lastTime = -1;
    /** 지난 검사 때 빔 경로가 막혔는지 (GUI 표시용). */
    private boolean blocked;
    /** 불러오는 중에는 칸 변경으로 충전을 지우지 않는다. */
    private boolean loading;
    /** 빔(22-6): 서버는 마지막으로 보낸 값, 클라이언트는 받은 값. 충전 중일 때만 켜진다. */
    private boolean beamActive;
    /** 빔 색에 쓰는 충전 천분율. 서버는 1%가 오를 때마다 보낸다. */
    private int beamPermille;
    /** 지난 검사 때 전지 에너지가 없어 진행도가 줄고 있었는지 (GUI 표시용). */
    private boolean decaying;
    /** 서버: 마지막으로 충전 소리를 낸 게임 시각 (설정 검사 간격과 상관없이 4초마다 내려고). */
    private long lastAmbient = Long.MIN_VALUE / 2;
    /** 클라이언트: 복원 완료 연출을 시작한 게임 시각. -1 = 없음. */
    private long burstStart = -1;

    /** GUI로 보내는 값: 0 충전 천분율, 1 상태, 2 남은 분. */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> permille();
                case 1 -> state();
                case 2 -> (int) minutesLeft();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return StellarStabilizerMenu.DATA_COUNT;
        }
    };

    public StellarStabilizerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STELLAR_STABILIZER.get(), pos, state);
    }

    public static void configure(Set<String> excluded, int cellsNeeded, long time, int interval, boolean openSky,
                                 double decay) {
        decayPerDay = decay;
        excludedDimensions = Set.copyOf(excluded);
        requiredCells = Math.max(1, Math.min(StellarStabilizerMenu.MAX_CELLS, cellsNeeded));
        chargeTime = time;
        checkInterval = interval;
        needsOpenSky = openSky;
    }

    private MinecraftServer server() {
        return level.getServer();
    }

    private boolean restored() {
        return level != null && !level.isClientSide && ApocalypseData.get(server()).isRestored();
    }

    private boolean allowedDimension() {
        return !excludedDimensions.contains(level.dimension().location().toString());
    }

    /** 칸에 든 전지 에너지 합 (가득 찬 전지 1개 = 1). */
    private double energy() {
        double sum = 0;
        for (int i = 0; i < requiredCells; i++) {
            ItemStack cell = slots.getItem(FIRST_CELL + i);
            if (cell.is(ModItems.SOLAR_CELL.get())) {
                sum += SolarCellItem.charge(cell);
            }
        }
        return sum < ENERGY_EPSILON ? 0 : sum;
    }

    /** 왼쪽 칸 전지부터 amount만큼 에너지를 뺀다. */
    private void drain(double amount) {
        for (int i = 0; i < requiredCells && amount > 0; i++) {
            ItemStack cell = slots.getItem(FIRST_CELL + i);
            if (!cell.is(ModItems.SOLAR_CELL.get())) {
                continue;
            }
            double charge = SolarCellItem.charge(cell);
            double used = Math.min(charge, amount);
            if (used > 0) {
                SolarCellItem.setCharge(cell, charge - used < ENERGY_EPSILON ? 0 : charge - used);
                amount -= used;
            }
        }
    }

    /** 충전 1틱에 드는 에너지 (가득 찬 전지 단위). */
    private static double energyPerTick() {
        return (double) requiredCells / chargeTime;
    }

    private boolean hasSun() {
        return slots.getItem(SUN).is(ModTags.STABILIZER_SUN_COORDINATES);
    }

    private boolean hasEarth() {
        return slots.getItem(EARTH).is(ModItems.EARTH_COORDINATES.get());
    }

    private boolean hasCoordinates() {
        return hasSun() && hasEarth();
    }

    /** 위로 쏘는 레이저 경로가 막혔는지. 신호기처럼 빛을 완전히 막는 블록이 있으면 막힘, 기반암은 통과. */
    private boolean pathBlocked() {
        if (!needsOpenSky) {
            return false;
        }
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, worldPosition.getX(), worldPosition.getZ());
        BlockPos.MutableBlockPos pos = worldPosition.mutable();
        for (int y = worldPosition.getY() + 1; y < top; y++) {
            pos.setY(y);
            BlockState state = level.getBlockState(pos);
            if (state.getLightBlock(level, pos) >= 15 && !state.is(Blocks.BEDROCK)) {
                return true;
            }
        }
        return false;
    }

    private long now() {
        return server().overworld().getDayTime();
    }

    @Override
    public void tickServer() {
        if (level.getGameTime() % checkInterval == 0) {
            check();
        }
    }

    private void check() {
        if (restored()) {
            lastTime = -1;
            decaying = false;
            syncBeam(false);
            return;
        }
        long time = now();
        long elapsed = lastTime >= 0 ? time - lastTime : 0;
        lastTime = time;
        boolean coordinates = hasCoordinates();
        boolean dimension = allowedDimension();
        blocked = coordinates && dimension && pathBlocked();
        double energy = energy();
        decaying = energy <= 0 && charged > 0 && !blocked;
        boolean working = coordinates && dimension && !blocked && energy > 0;
        if (elapsed > 0) {
            if (working) {
                double rate = energyPerTick();
                double needed = chargeTime - charged;
                double affordable = energy / rate;
                if (affordable + COMPLETE_MARGIN >= needed && elapsed + COMPLETE_MARGIN >= needed) {
                    // 이번 구간 안에 다 찬다: 필요한 만큼만 쓰고 바로 복원한다. 남는 시간은 버린다.
                    drain(needed * rate);
                    charged = chargeTime;
                } else {
                    double charging = Math.min(elapsed, affordable);
                    drain(charging * rate);
                    charged += charging;
                    // 전지가 바닥나 충전하지 못한 시간만큼만 줄어든다.
                    if (affordable < elapsed) {
                        decay(elapsed - charging);
                    }
                }
            } else if (decaying) {
                decay(elapsed);
            }
            setChanged();
        }
        if (charged + COMPLETE_MARGIN >= chargeTime) {
            complete();
            return;
        }
        boolean beam = working && energy() > 0;
        if (beam && level.getGameTime() - lastAmbient >= AMBIENT_INTERVAL) {
            lastAmbient = level.getGameTime();
            level.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        if (beam && level instanceof ServerLevel serverLevel) {
            SapAdvancements.onStabilizerCharging(serverLevel, worldPosition);
        }
        syncBeam(beam);
    }

    /** 전지 에너지가 없을 때 ticks 동안 진행도를 줄인다 (하루에 decayPerDay x 전체). */
    private void decay(double ticks) {
        if (ticks <= 0 || charged <= 0) {
            return;
        }
        charged = Math.max(0, charged - ticks * decayPerDay * chargeTime / DAY);
    }

    /** 복원 완료: 좌표만 쓰고(빈 전지는 남는다) 복원 상태를 켠다. 빔이 굵어지는 연출, 섬광, 높은 신호기 소리. */
    private void complete() {
        loading = true;
        slots.setItem(SUN, ItemStack.EMPTY);
        slots.setItem(EARTH, ItemStack.EMPTY);
        loading = false;
        charged = 0;
        lastTime = -1;
        blocked = false;
        decaying = false;
        setChanged();
        syncBeam(false);
        level.blockEvent(worldPosition, getBlockState().getBlock(), EVENT_RESTORED, 0);
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 4.0f, 1.5f);
        level.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 3.0f, 1.25f);
        if (level instanceof ServerLevel serverLevel) {
            SapNetwork.sendRestoreFlash(serverLevel);
            SapAdvancements.onRestored(serverLevel);
        }
        Apocalypse.setRestored(server(), true);
    }

    /** 클라이언트: 복원 완료 블록 이벤트를 받으면 연출 시작 시각을 기록한다. */
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == EVENT_RESTORED) {
            if (level != null && level.isClientSide) {
                burstStart = level.getGameTime();
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    /** 클라이언트: 복원 완료 연출이 시작된 게임 시각 (-1 = 없음). */
    public long burstStart() {
        return burstStart;
    }

    /** 빔 상태가 바뀌거나 충전이 1% 오르면 클라이언트에 블록 업데이트로 보낸다. */
    private void syncBeam(boolean active) {
        int permille = active ? permille() : 0;
        if (active == beamActive && permille / 10 == beamPermille / 10) {
            return;
        }
        beamActive = active;
        beamPermille = permille;
        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, 3);
    }

    /** 클라이언트: 빔을 그릴지. */
    public boolean beamActive() {
        return beamActive;
    }

    /** 클라이언트: 빔 색에 쓰는 충전 비율 (0~1). */
    public float beamProgress() {
        return beamPermille / 1000f;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Beam", beamActive);
        tag.putInt("BeamPermille", beamPermille);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * 빔이 화면 밖에서도 그려지도록 위로 길게 잡는다 (Forge의 BlockEntity 확장 메서드, NeoForge 1.20.1에도 있음.
     * 1.21 포팅 때는 렌더러 쪽으로 옮겨야 한다).
     */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                worldPosition.getX() + 1, worldPosition.getY() + 1024, worldPosition.getZ() + 1);
    }

    /** 오른쪽 클릭: 전용 GUI를 연다. 설정으로 전지 칸이 줄었으면 숨은 칸의 아이템은 먼저 돌려준다. */
    @Override
    public InteractionResult use(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        for (int i = FIRST_CELL + requiredCells; i < SIZE; i++) {
            ItemStack hidden = slots.removeItemNoUpdate(i);
            if (!hidden.isEmpty()) {
                setChanged();
                if (!player.getInventory().add(hidden)) {
                    player.drop(hidden, false);
                }
            }
        }
        MenuOpener.openWithCount(serverPlayer, this, requiredCells);
        return InteractionResult.CONSUME;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.solarapocalypseplus.stellar_stabilizer");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new StellarStabilizerMenu(id, inventory, slots, data, requiredCells);
    }

    private int state() {
        if (restored()) {
            return StellarStabilizerMenu.STATE_RESTORED;
        }
        if (decaying) {
            return StellarStabilizerMenu.STATE_NO_ENERGY;
        }
        if (!hasCoordinates() || energy() <= 0) {
            return StellarStabilizerMenu.STATE_NEEDS;
        }
        if (!allowedDimension()) {
            return StellarStabilizerMenu.STATE_WRONG_DIMENSION;
        }
        return blocked ? StellarStabilizerMenu.STATE_BLOCKED : StellarStabilizerMenu.STATE_CHARGING;
    }

    private int permille() {
        return (int) Math.min(999, charged * 1000 / Math.max(1, chargeTime));
    }

    private int percent() {
        return permille() / 10;
    }

    private long minutesLeft() {
        long left = (long) Math.ceil(Math.max(0, chargeTime - charged));
        return Math.max(1, (left + TICKS_PER_MINUTE - 1) / TICKS_PER_MINUTE);
    }

    @Override
    public Component statusText() {
        return switch (state()) {
            case StellarStabilizerMenu.STATE_RESTORED -> Component.translatable(KEY + "restored");
            case StellarStabilizerMenu.STATE_WRONG_DIMENSION -> Component.translatable(KEY + "wrong_dimension");
            case StellarStabilizerMenu.STATE_BLOCKED -> Component.translatable(KEY + "blocked", percent());
            case StellarStabilizerMenu.STATE_NO_ENERGY -> Component.translatable(KEY + "no_energy", percent());
            case StellarStabilizerMenu.STATE_CHARGING -> Component.translatable(KEY + "charging", percent(), minutesLeft());
            default -> Component.translatable(KEY + "needs");
        };
    }

    @Override
    @Nullable
    public Component shortStatus() {
        if (restored()) {
            return Component.translatable("solarapocalypseplus.jade.restored");
        }
        if (charged <= 0 && state() != StellarStabilizerMenu.STATE_CHARGING) {
            return null;
        }
        return Component.translatable("solarapocalypseplus.jade.charge", percent());
    }

    @Override
    public void dropContents() {
        if (level == null) {
            return;
        }
        Containers.dropContents(level, worldPosition, slots);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", slots.createTag());
        tag.putDouble("Charged", charged);
        tag.putLong("LastTime", lastTime);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Beam")) {
            // 클라이언트가 받은 빔 상태 (getUpdateTag). 저장 데이터에는 없다.
            beamActive = tag.getBoolean("Beam");
            beamPermille = tag.getInt("BeamPermille");
            return;
        }
        loading = true;
        slots.clearContent();
        ListTag items = tag.getList("Items", 10);
        for (int i = 0; i < items.size() && i < SIZE; i++) {
            slots.setItem(i, ItemStack.of(items.getCompound(i)));
        }
        loading = false;
        charged = tag.getDouble("Charged");
        lastTime = tag.contains("LastTime") ? tag.getLong("LastTime") : -1;
    }

    /** 장치의 칸. 장치에서 멀어지면 GUI가 닫힌다. */
    private final class Slots extends SimpleContainer {
        Slots() {
            super(SIZE);
        }

        /** 칸 순서를 지키도록 빈 칸도 그대로 저장한다 (SimpleContainer.createTag는 빈 칸을 건너뛴다). */
        @Override
        public ListTag createTag() {
            ListTag list = new ListTag();
            for (int i = 0; i < getContainerSize(); i++) {
                list.add(getItem(i).save(new CompoundTag()));
            }
            return list;
        }

        /** 내용이 바뀌어도 진행도는 남는다 (22-7). 저장만 표시한다. */
        @Override
        public void setChanged() {
            super.setChanged();
            if (!loading) {
                StellarStabilizerBlockEntity.this.setChanged();
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(StellarStabilizerBlockEntity.this, player);
        }
    }
}
