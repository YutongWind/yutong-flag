package com.yutong.flag.logic;

import java.util.List;

/**
 * Pure client-side draft of what the operator has typed or selected in the console.
 *
 * <p>Server snapshots are authoritative for the flag's actual state, but they never
 * edit this draft. Keeping raw text also preserves partially typed values across
 * screen rebuilds. Gallery selection is by content id, never by list position.</p>
 */
public final class FlagGuiDraft {
    public static final String DEFAULT_DISTANCE = "5";
    public static final String DEFAULT_DURATION = "10";
    public static final int TRANSFORM_FIELD_COUNT = 8;
    public static final int WAVE_FIELD = 7;

    private String distance = DEFAULT_DISTANCE;
    private String duration = DEFAULT_DURATION;
    private boolean moveUp = true;
    private final String[] transformFields = new String[TRANSFORM_FIELD_COUNT];
    private boolean mirrorHorizontal;
    private boolean mirrorVertical;
    private String galleryId = "";
    private boolean previewGallery;

    public FlagGuiDraft(FlagTransform initial) {
        FlagTransform source = initial == null ? FlagTransform.IDENTITY : initial;
        this.transformFields[0] = Float.toString(source.offsetX());
        this.transformFields[1] = Float.toString(source.offsetY());
        this.transformFields[2] = Float.toString(source.offsetZ());
        this.transformFields[3] = Float.toString(source.scale());
        this.transformFields[4] = Float.toString(source.yaw());
        this.transformFields[5] = Float.toString(source.pitch());
        this.transformFields[6] = Float.toString(source.roll());
        this.transformFields[WAVE_FIELD] = Float.toString(source.waveAmplitude());
        this.mirrorHorizontal = source.symmetry().mirrorsU();
        this.mirrorVertical = source.symmetry().mirrorsV();
    }

    public String distance() { return this.distance; }
    public void setDistance(String value) { this.distance = value == null ? "" : value; }
    public String duration() { return this.duration; }
    public void setDuration(String value) { this.duration = value == null ? "" : value; }
    public boolean moveUp() { return this.moveUp; }
    public void setMoveUp(boolean value) { this.moveUp = value; }

    public String transformField(int index) { return this.transformFields[index]; }
    public void setTransformField(int index, String value) {
        this.transformFields[index] = value == null ? "" : value;
    }
    public String waveAmplitudeText() { return this.transformFields[WAVE_FIELD]; }
    public void setWaveAmplitudeText(String value) { this.setTransformField(WAVE_FIELD, value); }

    public boolean mirrorsHorizontal() { return this.mirrorHorizontal; }
    public boolean mirrorsVertical() { return this.mirrorVertical; }
    public void toggleMirrorHorizontal() { this.mirrorHorizontal = !this.mirrorHorizontal; }
    public void toggleMirrorVertical() { this.mirrorVertical = !this.mirrorVertical; }

    public String selectedGalleryId() { return this.galleryId; }
    public boolean previewGallery() { return this.previewGallery; }
    public void setPreviewGallery(boolean value) { this.previewGallery = value; }

    /** Keep the same image selected when the server reorders or extends the gallery. */
    public void updateGallery(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            this.galleryId = "";
            this.previewGallery = false;
        } else if (!ids.contains(this.galleryId)) {
            boolean hadSelection = !this.galleryId.isEmpty();
            this.galleryId = ids.get(0);
            if (hadSelection) { this.previewGallery = false; }
        }
    }

    /** Advance from the selected id to its new neighbour in the current ordered list. */
    public void cycleGallery(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            this.galleryId = "";
            return;
        }
        int current = ids.indexOf(this.galleryId);
        int next = current < 0 ? 0 : (current + 1) % ids.size();
        this.galleryId = ids.get(next);
        this.previewGallery = true;
    }

    /** Parse the staged appearance. No server range checks are duplicated here. */
    public FlagTransform parseTransform() {
        try {
            float[] values = new float[TRANSFORM_FIELD_COUNT];
            for (int i = 0; i < values.length; i++) {
                String raw = this.transformFields[i];
                if (raw == null) { return null; }
                values[i] = Float.parseFloat(raw.trim());
                if (!Float.isFinite(values[i])) { return null; }
            }
            return new FlagTransform(values[0], values[1], values[2], values[3], values[4], values[5], values[6],
                    values[WAVE_FIELD], FlagSymmetry.of(this.mirrorHorizontal, this.mirrorVertical));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /** Parse only the flutter field for the dedicated amplitude action. */
    public Float parseWaveAmplitude() {
        try {
            String raw = this.transformFields[WAVE_FIELD];
            if (raw == null) { return null; }
            float value = Float.parseFloat(raw.trim());
            return Float.isFinite(value) ? value : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
