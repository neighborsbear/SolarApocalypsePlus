package com.neighborsbear.solarapocalypseplus.world.item;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 태양 전지 (22-4). 태양 집열기에 넣어 낮 동안 충전하고, 항성 안정화 장치에 넣는다.
 * 충전량은 0~1 비율로 아이템 NBT "Charge"에 저장한다 (클라이언트가 서버 설정을 몰라도 막대를 그릴 수 있게).
 */
public class SolarCellItem extends Item {
    private static final String TAG = "Charge";
    private static final int BAR_COLOR = 0xFFC83C;

    public SolarCellItem(Properties properties) {
        super(properties);
    }

    public static double charge(ItemStack stack) {
        return stack.getTag() == null ? 0.0 : Mth.clamp(stack.getTag().getDouble(TAG), 0.0, 1.0);
    }

    public static void setCharge(ItemStack stack, double charge) {
        stack.getOrCreateTag().putDouble(TAG, Mth.clamp(charge, 0.0, 1.0));
    }

    public static boolean isFull(ItemStack stack) {
        return charge(stack) >= 1.0;
    }

    /** 가득 찬 전지 (창작 탭용). */
    public static ItemStack full(Item item) {
        ItemStack stack = new ItemStack(item);
        setCharge(stack, 1.0);
        return stack;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return (int) Math.round(13.0 * charge(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isFull(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.solarapocalypseplus.solar_cell.charge", (int) Math.floor(charge(stack) * 100)));
    }
}
