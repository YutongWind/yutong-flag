package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Registration/entry-point guards for the r34 operator tool. These inspect compiled
 * shape only, so Forge registries and the dedicated/client distributions stay untouched.
 */
class FlagDebugContractTest {
    private record ClassShape(String superName, Map<String, String> fields, Map<String, String> methods,
                              Set<String> strings) {
        boolean method(String name, String descriptor) { return descriptor.equals(methods.get(name)); }
    }

    private static ClassShape shape(String internalName) throws IOException {
        Map<String, String> fields = new HashMap<>();
        Map<String, String> methods = new HashMap<>();
        Set<String> strings = new HashSet<>();
        try (InputStream raw = FlagDebugContractTest.class.getClassLoader()
                .getResourceAsStream(internalName + ".class")) {
            assertNotNull(raw, "compiled class must be on the logic-test classpath: " + internalName);
            try (DataInputStream in = new DataInputStream(raw)) {
                assertEquals(0xCAFEBABE, in.readInt());
                in.readUnsignedShort();
                in.readUnsignedShort();
                String[] utf8 = new String[in.readUnsignedShort()];
                for (int i = 1; i < utf8.length; i++) {
                    int tag = in.readUnsignedByte();
                    switch (tag) {
                        case 1 -> { utf8[i] = in.readUTF(); strings.add(utf8[i]); }
                        case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipBytes(4);
                        case 5, 6 -> { in.skipBytes(8); i++; }
                        case 7, 8, 16, 19, 20 -> in.skipBytes(2);
                        case 15 -> in.skipBytes(3);
                        default -> throw new IOException("unexpected constant-pool tag " + tag);
                    }
                }
                in.readUnsignedShort();
                in.readUnsignedShort();
                String superName = utf8[in.readUnsignedShort()];
                in.skipBytes(in.readUnsignedShort() * 2);
                int fieldCount = in.readUnsignedShort();
                for (int i = 0; i < fieldCount; i++) {
                    in.readUnsignedShort();
                    String name = utf8[in.readUnsignedShort()];
                    fields.put(name, utf8[in.readUnsignedShort()]);
                    int attributes = in.readUnsignedShort();
                    for (int a = 0; a < attributes; a++) {
                        in.readUnsignedShort();
                        in.skipBytes(in.readInt());
                    }
                }
                int methodCount = in.readUnsignedShort();
                for (int i = 0; i < methodCount; i++) {
                    in.readUnsignedShort();
                    String name = utf8[in.readUnsignedShort()];
                    methods.put(name, utf8[in.readUnsignedShort()]);
                    int attributes = in.readUnsignedShort();
                    for (int a = 0; a < attributes; a++) {
                        in.readUnsignedShort();
                        in.skipBytes(in.readInt());
                    }
                }
                return new ClassShape(superName, fields, methods, strings);
            }
        }
    }

    @Test
    void wrenchIsARegisteredItemWithBothInteractionPaths() throws IOException {
        ClassShape items = shape("com/yutong/flag/registry/ModItems");
        assertEquals("Lnet/minecraftforge/registries/RegistryObject;", items.fields().get("FLAG_WRENCH"));
        assertTrue(items.strings().contains("flag_wrench"), "the wrench item id must be registered");

        ClassShape wrench = shape("com/yutong/flag/item/FlagWrenchItem");
        assertTrue(wrench.strings().contains("net/minecraft/world/item/Item"),
                "the wrench debug item must extend Minecraft's Item");
        assertTrue(wrench.method("useOn", "(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"));
        assertTrue(wrench.method("use", "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResultHolder;"));
    }

    @Test
    void wrenchScreenDoesNotPauseTheIntegratedServer() throws IOException {
        ClassShape screen = shape("com/yutong/flag/client/WrenchScreen");
        assertTrue(screen.strings().contains("net/minecraft/client/gui/screens/Screen"),
                "the wrench console must extend Minecraft's Screen");
        assertTrue(screen.method("isPauseScreen", "()Z"), "the wrench console must override Screen.isPauseScreen");
    }

    @Test
    void serverDebugEntryPointsExistInTheCompiledService() throws IOException {
        ClassShape service = shape("com/yutong/flag/debug/DebugService");
        assertTrue(service.method("previewBatch", "(Lnet/minecraft/server/level/ServerPlayer;ILcom/yutong/flag/logic/FlagBatchOperation;)Z"));
        assertTrue(service.method("previewImage", "(Lnet/minecraft/server/level/ServerPlayer;ILjava/lang/String;)Z"));
        assertTrue(service.strings().contains("importLocal"),
                "batch image replacement must resolve PNG filenames through the server library importer");
        assertTrue(service.strings().contains("broadcastGallery"),
                "a newly imported source image must be published to gallery viewers");
        assertTrue(service.method("confirm", "(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z"));
        assertTrue(service.method("undo", "(Lnet/minecraft/server/level/ServerPlayer;)Z"));
        assertTrue(service.method("gate", "(Lnet/minecraft/server/level/ServerPlayer;Lcom/yutong/flag/debug/DebugService$Session;Ljava/lang/String;)Z"),
                "batch preview, direct paste, confirm and undo must pass through the shared operator/rate gate");
        assertFalse(service.methods().containsKey("previewClone"), "directional copy preview must be removed");
        assertFalse(service.methods().containsKey("previewCloneAhead"), "directional copy preview must be removed");
    }

    @Test
    void wrenchScreenHasNoDirectionalCloneControlsAndCanSubmitImageInput() throws IOException {
        ClassShape screen = shape("com/yutong/flag/client/WrenchScreen");
        assertTrue(screen.strings().stream().noneMatch(value -> value.startsWith("clone:")),
                "the wrench panel must not send directional copy actions");
        assertFalse(screen.strings().contains("debug.yutong_flag.clone.north"));
        assertFalse(screen.strings().contains("lineLength"));
        assertTrue(screen.strings().contains("debug.yutong_flag.image_hint"));
        assertTrue(screen.methods().containsKey("keyPressed"));
    }

    @Test
    void bothConsolesRouteGalleryButtonsToTheBoundedPreviewPicker() throws IOException {
        ClassShape overlay = shape("com/yutong/flag/client/ImagePickerOverlay");
        assertTrue(overlay.methods().containsKey("render"));
        assertTrue(overlay.methods().containsKey("mouseClicked"));
        assertTrue(overlay.methods().containsKey("keyPressed"));
        assertTrue(overlay.strings().contains("gui.yutong_flag.picker.server_title"));
        assertTrue(overlay.strings().contains("gui.yutong_flag.picker.local_title"));

        ClassShape core = shape("com/yutong/flag/client/FlagControlScreen");
        assertTrue(core.strings().contains("com/yutong/flag/client/ImagePickerOverlay"));
        assertTrue(core.strings().contains("gui.yutong_flag.open_gallery"));
        assertTrue(core.strings().contains("gui.yutong_flag.open_local_gallery"));
        assertFalse(core.methods().containsKey("cycleLocalGallery"), "local gallery must not advance by clicking a cycling button");
        assertFalse(core.methods().containsKey("cycleServerGallery"), "server gallery must not advance by clicking a cycling button");

        ClassShape wrench = shape("com/yutong/flag/client/WrenchScreen");
        assertTrue(wrench.strings().contains("com/yutong/flag/client/ImagePickerOverlay"));
        assertTrue(wrench.strings().contains("debug.yutong_flag.pick_gallery"));
        assertTrue(wrench.methods().containsKey("rememberGallery"));
    }

    @Test
    void batchPreviewClickOnlySuggestsTheConfirmationCommand() throws IOException {
        ClassShape service = shape("com/yutong/flag/debug/DebugService");
        assertTrue(service.method("confirmationCommand", "(Ljava/lang/String;)Lnet/minecraft/network/chat/Component;"));
        assertTrue(service.strings().contains("net/minecraft/network/chat/ClickEvent$Action"));
        assertTrue(service.strings().contains("SUGGEST_COMMAND"),
                "clicking the preview command must only fill the chat input");
        assertFalse(service.strings().contains("RUN_COMMAND"),
                "a preview click must never submit the confirmation command");
        assertTrue(service.strings().contains("withClickEvent"));
        assertTrue(service.strings().contains("withHoverEvent"));
        assertTrue(service.strings().contains("net/minecraft/ChatFormatting"),
                "the confirmation command must be styled separately from its surrounding preview text");
        assertTrue(service.strings().contains("AQUA"));
        assertTrue(service.strings().contains("withColor"));
        assertTrue(service.strings().contains("debug.yutong_flag.preview_click_hint"),
                "the clickable command must explain that Enter is still required");

        ClassShape screen = shape("com/yutong/flag/client/WrenchScreen");
        assertTrue(screen.strings().contains("com/yutong/flag/logic/FlagBatchPrompt"));
        assertTrue(screen.strings().contains("debug.yutong_flag.preview_suffix"),
                "the wrench console keeps showing the complete confirmation command as plain text");
    }

    @Test
    void copiedHeightIsSessionSnapshotDataRatherThanATemplateComponent() throws IOException {
        ClassShape session = shape("com/yutong/flag/debug/DebugService$Session");
        assertEquals("D", session.fields().get("sourceOffsetY"));
        ClassShape service = shape("com/yutong/flag/debug/DebugService");
        assertTrue(service.strings().contains("relativeHeight"),
                "capture the source entity's current lift relative to its own default height");
        assertTrue(service.strings().contains("settledAtOffset"),
                "a clone is stopped at the copied lift above its new pole base");
        assertTrue(service.strings().contains("restoreMotionState"),
                "the new clone must receive its lifted position authoritatively on the server");
        assertFalse(service.strings().contains("setSourceOffset"),
                "height is not a client-submitted value");
    }

    @Test
    void visibilityDefaultsAreWiredThroughTheNamedBooleanConfig() throws IOException {
        ClassShape config = shape("com/yutong/flag/config/FlagConfig");
        assertEquals("Lnet/minecraftforge/common/ForgeConfigSpec$BooleanValue;", config.fields().get("DEFAULT_FLAG_VISIBLE"));
        assertTrue(config.method("defaultFlagVisible", "()Z"));
        assertTrue(config.strings().contains("defaultFlagVisible"));
        assertTrue(shape("com/yutong/flag/logic/FlagRecord").strings().contains("defaultFlagVisible"),
                "legacy records without a saved visibility field use the configured default");
        assertTrue(shape("com/yutong/flag/logic/FlagService").strings().contains("defaultFlagVisible"),
                "newly placed flags use the configured default before any explicit show/hide or image application");
    }
}
