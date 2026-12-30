package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chat confirmation uses the existing preview token and only suggests the command. */
class FlagBatchPromptTest {
    @Test
    void confirmationCommandIsThePlainFlagbatchConfirmCommand() {
        String command = FlagBatchPrompt.confirmCommand("822D3091");
        assertEquals("/flagbatch confirm 822D3091", command);
        assertTrue(command.startsWith(FlagBatchPrompt.COMMAND_PREFIX));
        assertFalse(command.contains("\n"));
    }

    @Test
    void missingOrBlankTokenProducesNoCommand() {
        assertEquals("", FlagBatchPrompt.confirmCommand(null));
        assertEquals("", FlagBatchPrompt.confirmCommand(""));
        assertEquals("", FlagBatchPrompt.confirmCommand("   "));
        assertEquals("/flagbatch confirm ABCD1234", FlagBatchPrompt.confirmCommand("  ABCD1234  "));
    }

    @Test
    void onlyThePreviewNoticeGetsTheConfirmationPrompt() {
        assertTrue(FlagBatchPrompt.isPreviewNotice(FlagBatchPrompt.PREVIEW_KEY));
        assertFalse(FlagBatchPrompt.isPreviewNotice("debug.yutong_flag.batch_done"));
        assertFalse(FlagBatchPrompt.isPreviewNotice(null));
    }
}
