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
    public static final int TRANSFORM_FIELD_COUNT = 7;

    private String distance = DEFAULT_DISTANCE;
    private String duration = DEFAULT_DURATION;
    private boolean moveUp = true;
    private final String[] transformFields = new String[TRANSFORM_FIELD_COUNT];
    private int waveDetentIndex;
    private boolean mirrorHorizontal;
    private boolean mirrorVertical;
    private String galleryId = "";
    private boolean previewGallery;
    private int risingAction;
    private int fallingAction;
    private String risingDistance = "";
    private String risingDuration = "";
    private String fallingDistance = "";
    private String fallingDuration = "";
    private String panelName = "";

    public FlagGuiDraft(FlagTransform initial) {
        FlagTransform source = initial == null ? FlagTransform.IDENTITY : initial;
        this.transformFields[0] = Float.toString(source.offsetX());
        this.transformFields[1] = Float.toString(source.offsetY());
        this.transformFields[2] = Float.toString(source.offsetZ());
        this.transformFields[3] = Float.toString(source.scale());
        this.transformFields[4] = Float.toString(source.yaw());
        this.transformFields[5] = Float.toString(source.pitch());
        this.transformFields[6] = Float.toString(source.roll());
        this.waveDetentIndex = FlagWaveDetents.nearestIndex(source.waveAmplitude());
        this.mirrorHorizontal = source.symmetry().mirrorsU();
        this.mirrorVertical = source.symmetry().mirrorsV();
    }

    public FlagGuiDraft(FlagTransform initial, FlagRedstoneRule rule) {
        this(initial);
        FlagRedstoneRule source = rule == null ? FlagRedstoneRule.NONE : rule;
        this.risingAction = source.rising().action().ordinal();
        this.fallingAction = source.falling().action().ordinal();
        this.risingDistance = number(source.rising().distance());
        this.risingDuration = number(source.rising().duration());
        this.fallingDistance = number(source.falling().distance());
        this.fallingDuration = number(source.falling().duration());
    }

    private static String number(double value) { return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString(); }

    /**
     * Adopt only authoritative fields which changed since the last accepted snapshot.
     * Untouched and partially edited fields stay exactly as the operator left them.
     */
    public boolean adoptCommittedTransform(FlagTransform previous, FlagTransform current) {
        if (previous == null || current == null) { return false; }
        boolean changed = false;
        float[] before = {previous.offsetX(), previous.offsetY(), previous.offsetZ(), previous.scale(),
                previous.yaw(), previous.pitch(), previous.roll()};
        float[] after = {current.offsetX(), current.offsetY(), current.offsetZ(), current.scale(),
                current.yaw(), current.pitch(), current.roll()};
        for (int i = 0; i < before.length; i++) {
            if (Float.compare(before[i], after[i]) != 0) {
                this.transformFields[i] = Float.toString(after[i]);
                changed = true;
            }
        }
        if (Float.compare(previous.waveAmplitude(), current.waveAmplitude()) != 0) {
            this.waveDetentIndex = FlagWaveDetents.nearestIndex(current.waveAmplitude());
            changed = true;
        }
        if (previous.symmetry() != current.symmetry()) {
            this.mirrorHorizontal = current.symmetry().mirrorsU();
            this.mirrorVertical = current.symmetry().mirrorsV();
            changed = true;
        }
        if (changed) { this.previewGallery = false; }
        return changed;
    }

    public boolean adoptCommittedRedstone(FlagRedstoneRule previous, FlagRedstoneRule current) {
        FlagRedstoneRule before = previous == null ? FlagRedstoneRule.NONE : previous;
        FlagRedstoneRule after = current == null ? FlagRedstoneRule.NONE : current;
        boolean changed = false;
        if (!before.rising().equals(after.rising())) {
            this.risingAction = after.rising().action().ordinal();
            this.risingDistance = number(after.rising().distance());
            this.risingDuration = number(after.rising().duration());
            changed = true;
        }
        if (!before.falling().equals(after.falling())) {
            this.fallingAction = after.falling().action().ordinal();
            this.fallingDistance = number(after.falling().distance());
            this.fallingDuration = number(after.falling().duration());
            changed = true;
        }
        return changed;
    }

    public boolean adoptCommittedInputs(FlagConsoleInputs previous, FlagConsoleInputs current) {
        FlagConsoleInputs before = previous == null ? FlagConsoleInputs.DEFAULT : previous;
        FlagConsoleInputs after = current == null ? FlagConsoleInputs.DEFAULT : current;
        boolean changed = false;
        if (Double.compare(before.distance(), after.distance()) != 0) {
            this.distance = number(after.distance());
            changed = true;
        }
        if (Double.compare(before.duration(), after.duration()) != 0) {
            this.duration = number(after.duration());
            changed = true;
        }
        if (before.up() != after.up()) {
            this.moveUp = after.up();
            changed = true;
        }
        return changed;
    }

    /** A committed image is real server state, not a local gallery preview. */
    public boolean adoptCommittedImage(String currentImageId) {
        String id = currentImageId == null ? "" : currentImageId;
        if (id.equals(this.galleryId) && !this.previewGallery) { return false; }
        this.galleryId = id;
        this.previewGallery = false;
        return true;
    }
    public int risingAction() { return this.risingAction; }
    public int fallingAction() { return this.fallingAction; }
    public void cycleRisingAction() { this.risingAction = (this.risingAction + 1) % FlagRedstoneAction.values().length; }
    public void cycleFallingAction() { this.fallingAction = (this.fallingAction + 1) % FlagRedstoneAction.values().length; }
    public String risingDistance() { return this.risingDistance; }
    public String risingDuration() { return this.risingDuration; }
    public String fallingDistance() { return this.fallingDistance; }
    public String fallingDuration() { return this.fallingDuration; }
    public void setRisingDistance(String value) { this.risingDistance = value == null ? "" : value; }
    public void setRisingDuration(String value) { this.risingDuration = value == null ? "" : value; }
    public void setFallingDistance(String value) { this.fallingDistance = value == null ? "" : value; }
    public void setFallingDuration(String value) { this.fallingDuration = value == null ? "" : value; }
    public String panelName() { return this.panelName; }
    public void setPanelName(String value) { this.panelName = value == null ? "" : value; }

    public FlagRedstoneRule parseRedstoneRule() {
        try {
            FlagRedstoneAction rising = FlagRedstoneAction.fromId(this.risingAction);
            FlagRedstoneAction falling = FlagRedstoneAction.fromId(this.fallingAction);
            double rd = rising.needsPlan() ? Double.parseDouble(this.risingDistance.trim()) : 0.0D;
            double rt = rising.needsPlan() ? Double.parseDouble(this.risingDuration.trim()) : 0.0D;
            double fd = falling.needsPlan() ? Double.parseDouble(this.fallingDistance.trim()) : 0.0D;
            double ft = falling.needsPlan() ? Double.parseDouble(this.fallingDuration.trim()) : 0.0D;
            if (!Double.isFinite(rd) || !Double.isFinite(rt) || !Double.isFinite(fd) || !Double.isFinite(ft)) { return null; }
            return new FlagRedstoneRule(new FlagRedstoneRule.Edge(rising, rd, rt), new FlagRedstoneRule.Edge(falling, fd, ft));
        } catch (NumberFormatException exception) { return null; }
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
    /** The slider position is a whole notch, never a free-form interpolation. */
    public int waveDetentIndex() { return this.waveDetentIndex; }
    public void setWaveDetentIndex(int index) { this.waveDetentIndex = FlagWaveDetents.clampIndex(index); }
    public float waveAmplitude() { return FlagWaveDetents.valueAt(this.waveDetentIndex); }

    public boolean mirrorsHorizontal() { return this.mirrorHorizontal; }
    public boolean mirrorsVertical() { return this.mirrorVertical; }
    public void toggleMirrorHorizontal() { this.mirrorHorizontal = !this.mirrorHorizontal; }
    public void toggleMirrorVertical() { this.mirrorVertical = !this.mirrorVertical; }

    public String selectedGalleryId() { return this.galleryId; }
    public boolean previewGallery() { return this.previewGallery; }
    public void setPreviewGallery(boolean value) { this.previewGallery = value; }

    /** Picked from the gallery window: preview this exact existing id only. */
    void setGalleryIdForPreview(String id) {
        this.galleryId = id;
        this.previewGallery = true;
    }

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
                    this.waveAmplitude(), FlagSymmetry.of(this.mirrorHorizontal, this.mirrorVertical));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /** Only the selected notch is submitted by the dedicated amplitude action. */
    public Float parseWaveAmplitude() {
        return this.waveAmplitude();
    }
}
