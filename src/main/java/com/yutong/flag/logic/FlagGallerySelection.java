package com.yutong.flag.logic;

import java.util.List;

/** Explicit gallery picker selection; selecting only previews and never submits a style. */
public final class FlagGallerySelection {
    private FlagGallerySelection() {
    }

    public static boolean select(FlagGuiDraft draft, List<String> ids, String id) {
        if (draft == null || ids == null || id == null || id.isEmpty() || !ids.contains(id)) {
            return false;
        }
        draft.setGalleryIdForPreview(id);
        return true;
    }
}
