package com.yutong.flag.logic;

/**
 * Shared text contract for batch-preview confirmation. Chat may style the
 * confirmation command as an aqua, underlined click-to-suggest action, but the
 * command is only placed in the input bar; the player still submits it with Enter.
 */
public final class FlagBatchPrompt {
    public static final String PREVIEW_KEY = "debug.yutong_flag.preview_batch";
    public static final String SUFFIX_KEY = "debug.yutong_flag.preview_suffix";
    public static final String CLICK_HINT_KEY = "debug.yutong_flag.preview_click_hint";
    public static final String COMMAND_PREFIX = "/flagbatch confirm ";

    private FlagBatchPrompt() {
    }

    public static String confirmCommand(String token) {
        if (token == null || token.trim().isEmpty()) {
            return "";
        }
        return COMMAND_PREFIX + token.trim();
    }

    public static boolean isPreviewNotice(String noticeKey) {
        return PREVIEW_KEY.equals(noticeKey);
    }
}
