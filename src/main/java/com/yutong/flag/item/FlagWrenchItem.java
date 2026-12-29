package com.yutong.flag.item;

import com.yutong.flag.block.SpecialFlagBlockEntity;
import com.yutong.flag.debug.DebugService;
import com.yutong.flag.logic.FlagService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Operator-only entry point for templates, previews, clones and the wrench console. */
public final class FlagWrenchItem extends Item {
    public FlagWrenchItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (!(context.getLevel() instanceof ServerLevel level) || !(player instanceof ServerPlayer server)) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(context.getClickedPos()) instanceof SpecialFlagBlockEntity core
                && FlagService.isCoreStillValid(level, core.getBlockPos(), core)) {
            if (!DebugService.pickSource(server, core.getBlockPos())) { DebugService.tell(server); }
            return InteractionResult.CONSUME;
        }
        if (player.isShiftKeyDown()) {
            if (!DebugService.pasteDirect(server, context.getClickedPos().relative(context.getClickedFace()))) {
                DebugService.tell(server);
            }
            return InteractionResult.CONSUME;
        }
        DebugService.openWrench(server);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel && player instanceof ServerPlayer server) {
            if (player.isShiftKeyDown()) {
                BlockHitResult hit = DebugService.rayTarget(server);
                if (hit != null) {
                    if (!DebugService.pasteDirect(server, hit.getBlockPos().relative(hit.getDirection()))) {
                        DebugService.tell(server);
                    }
                    return InteractionResultHolder.consume(stack);
                }
            }
            DebugService.openWrench(server);
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.yutong_flag.wrench.use").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.yutong_flag.wrench.paste").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("tooltip.yutong_flag.wrench.op").withStyle(ChatFormatting.DARK_GRAY));
    }
}
