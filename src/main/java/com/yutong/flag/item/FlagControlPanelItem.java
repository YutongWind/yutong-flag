package com.yutong.flag.item;

import com.yutong.flag.block.SpecialFlagBlockEntity;
import com.yutong.flag.logic.ControlTarget;
import com.yutong.flag.logic.FlagRecord;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.network.ModNetwork;
import com.yutong.flag.network.OpenControlGuiPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** Handheld remote bound to one flag UUID. Rebinding changes only this stack, never the flag's saved data. */
public final class FlagControlPanelItem extends Item {
    public static final String TAG_ID = "BoundFlag";
    public static final String TAG_NAME = "BoundName";

    public FlagControlPanelItem(Properties properties) { super(properties); }

    @Nullable
    public static UUID boundId(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof FlagControlPanelItem)) { return null; }
        CompoundTag tag = stack.getTag();
        return tag != null && tag.hasUUID(TAG_ID) ? tag.getUUID(TAG_ID) : null;
    }

    public static void setBinding(ItemStack stack, UUID id, String name) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putUUID(TAG_ID, id);
        tag.putString(TAG_NAME, name);
    }

    public static void clearBinding(ItemStack stack) {
        if (stack.getTag() == null) { return; }
        stack.getTag().remove(TAG_ID);
        stack.getTag().remove(TAG_NAME);
    }

    public static boolean bindToCore(ServerPlayer player, InteractionHand hand, FlagRecord record) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof FlagControlPanelItem) || record == null) { return false; }
        setBinding(stack, record.id(), record.name());
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        player.displayClientMessage(Component.translatable("message.yutong_flag.panel_bound", record.name()).withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    /** Shift-right-click any tower piece to bind this held panel to its active core. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) { return InteractionResult.PASS; }
        if (!(context.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        SpecialFlagBlockEntity core = findCore(level, context.getClickedPos());
        if (core == null || !core.isActivated() || core.getRecord() == null
                || !FlagService.isCoreStillValid(level, core.getBlockPos(), core)) {
            return InteractionResult.FAIL;
        }
        return bindToCore(serverPlayer, context.getHand(), core.getRecord()) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    /** Walk only through contiguous parts of a tower; unrelated blocks never resolve to a core. */
    @Nullable
    private static SpecialFlagBlockEntity findCore(net.minecraft.server.level.ServerLevel level, BlockPos clicked) {
        BlockEntity direct = level.getBlockEntity(clicked);
        if (direct instanceof SpecialFlagBlockEntity pole) { return pole; }
        BlockState clickedState = level.getBlockState(clicked);
        boolean base = clickedState.is(com.yutong.flag.registry.ModBlocks.FLAG_BASE.get());
        boolean pole = clickedState.is(com.yutong.flag.registry.ModBlocks.FLAG_POLE.get());
        boolean top = clickedState.is(com.yutong.flag.registry.ModBlocks.FLAG_TOP.get());
        if (!base && !pole && !top) { return null; }
        BlockPos cursor = clicked;
        if (top) { cursor = cursor.below(); }
        if (top || pole) {
            while (level.getBlockState(cursor).is(com.yutong.flag.registry.ModBlocks.FLAG_POLE.get())) {
                cursor = cursor.below();
            }
        }
        BlockEntity candidate = level.getBlockEntity(cursor);
        if (!(candidate instanceof SpecialFlagBlockEntity core)) { return null; }
        // For a base click the only allowed relative position is directly below the core.
        if (base && !clicked.equals(core.getBlockPos().below())) { return null; }
        return core;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) { openPanel(server, hand); }
        return InteractionResultHolder.success(stack);
    }

    /** Always opens a screen, including when the stored UUID is unbound or its old flag was destroyed. */
    public static void openPanel(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof FlagControlPanelItem)) { return; }
        UUID id = boundId(stack);
        int handOrdinal = hand == InteractionHand.OFF_HAND ? 1 : 0;
        boolean canUpload = player.hasPermissions(com.yutong.flag.config.FlagConfig.requiredPermissionLevel());
        if (id == null) {
            ModNetwork.sendOpenGui(player, new OpenControlGuiPacket(ControlTarget.unboundPanel(),
                    FlagService.blankSnapshot(net.minecraft.core.BlockPos.ZERO, com.yutong.flag.logic.RequestResult.UNKNOWN_FLAG, canUpload), false, handOrdinal));
            FlagService.sendGallery(player);
            return;
        }
        com.yutong.flag.logic.FlagDirectorySavedData.Entry entry = com.yutong.flag.logic.FlagDirectorySavedData.get(player.server).findById(id);
        if (entry == null) {
            ModNetwork.sendOpenGui(player, new OpenControlGuiPacket(ControlTarget.unboundPanel(),
                    FlagService.blankSnapshot(net.minecraft.core.BlockPos.ZERO, com.yutong.flag.logic.RequestResult.UNKNOWN_FLAG, canUpload), true, handOrdinal));
            FlagService.sendGallery(player);
            return;
        }
        ControlTarget target = ControlTarget.panel(entry.dimension(), entry.pole());
        ModNetwork.sendOpenGui(player, new OpenControlGuiPacket(target, FlagService.snapshot(player, target), true, handOrdinal));
        FlagService.sendGallery(player);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        UUID id = boundId(stack);
        String name = stack.getTag() == null ? "" : stack.getTag().getString(TAG_NAME);
        if (id == null) {
            lines.add(Component.translatable("tooltip.yutong_flag.panel.unbound").withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("tooltip.yutong_flag.panel.bound", name.isEmpty() ? id.toString() : name).withStyle(ChatFormatting.AQUA));
        }
        lines.add(Component.translatable("tooltip.yutong_flag.panel.help").withStyle(ChatFormatting.DARK_GRAY));
    }
}
