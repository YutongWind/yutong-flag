package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression guard for r30's invisible cloth: its renderer required a binding
 * that only existed in server-side fields/NBT. Inspect compiled shape without
 * loading Minecraft classes into the pure-JVM test process.
 */
class FlagEntitySyncContractTest {
    private static final String ENTITY_CLASS = "com/yutong/flag/entity/FlagEntity.class";
    private static final String ACCESSOR = "Lnet/minecraft/network/syncher/EntityDataAccessor;";

    @Test
    void bindingIsAnEntityDataAccessorWithNoClientInvisibleShadowFields() throws IOException {
        Map<String, String> fields = new HashMap<>();
        boolean optionalBlockPosSerializer = false;
        try (InputStream raw = FlagEntitySyncContractTest.class.getClassLoader().getResourceAsStream(ENTITY_CLASS)) {
            assertNotNull(raw, "compiled FlagEntity must be on the logic-test classpath");
            try (DataInputStream in = new DataInputStream(raw)) {
                assertEquals(0xCAFEBABE, in.readInt(), "class file magic");
                in.readUnsignedShort();
                in.readUnsignedShort();
                String[] utf8 = new String[in.readUnsignedShort()];
                for (int i = 1; i < utf8.length; i++) {
                    int tag = in.readUnsignedByte();
                    switch (tag) {
                        case 1 -> utf8[i] = in.readUTF();
                        case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipBytes(4);
                        case 5, 6 -> { in.skipBytes(8); i++; }
                        case 7, 8, 16, 19, 20 -> in.skipBytes(2);
                        case 15 -> in.skipBytes(3);
                        default -> throw new IOException("unexpected constant-pool tag " + tag);
                    }
                }
                for (String entry : utf8) {
                    optionalBlockPosSerializer |= "OPTIONAL_BLOCK_POS".equals(entry);
                }
                in.skipBytes(6); // class access flags, this_class, super_class
                in.skipBytes(in.readUnsignedShort() * 2); // interfaces
                int fieldCount = in.readUnsignedShort();
                for (int i = 0; i < fieldCount; i++) {
                    in.readUnsignedShort();
                    String name = utf8[in.readUnsignedShort()];
                    String descriptor = utf8[in.readUnsignedShort()];
                    fields.put(name, descriptor);
                    int attributes = in.readUnsignedShort();
                    for (int a = 0; a < attributes; a++) {
                        in.readUnsignedShort();
                        in.skipBytes(in.readInt());
                    }
                }
            }
        }
        assertEquals(ACCESSOR, fields.get("DATA_BOUND_POS"), "the guard must read a synced entity accessor");
        assertEquals(ACCESSOR, fields.get("DATA_VISIBLE"), "visibility must be an entity data accessor, not server-only state");
        assertFalse(fields.containsKey("hasBinding"), "a server-only binding flag hides the client cloth");
        assertFalse(fields.containsKey("visible"), "client rendering must not depend on a non-synced shadow field");
        assertFalse(fields.containsKey("boundX"));
        assertFalse(fields.containsKey("boundY"));
        assertFalse(fields.containsKey("boundZ"));
        assertTrue(optionalBlockPosSerializer, "the binding must use the optional block-position serializer");
    }
}
