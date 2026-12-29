package com.yutong.flag.logic;

/**
 * The reusable, non-identity part of a flag system. A template is a snapshot:
 * copying it never shares a record, UUID, name, position, entity or live motion.
 */
public record FlagTemplate(String imageId, FlagTransform transform, FlagFacing facing, boolean visible,
                           FlagRedstoneRule redstoneRule, FlagConsoleInputs motionInputs) {
    public FlagTemplate {
        imageId = imageId == null ? "" : imageId;
        transform = transform == null ? FlagTransform.IDENTITY : transform;
        facing = facing == null ? FlagFacing.NORTH : facing;
        redstoneRule = redstoneRule == null ? FlagRedstoneRule.NONE : redstoneRule;
        motionInputs = motionInputs == null ? FlagConsoleInputs.DEFAULT : motionInputs;
    }

    public static FlagTemplate of(FlagRecord record, FlagRedstoneRule rule, FlagConsoleInputs inputs) {
        if (record == null) { throw new IllegalArgumentException("record"); }
        return new FlagTemplate(record.imageId(), record.transform(), FlagFacing.parse(record.facing().getName()),
                record.isVisible(), rule, inputs);
    }

    public FlagTemplate withImage(String value) {
        return new FlagTemplate(value, transform, facing, visible, redstoneRule, motionInputs);
    }

    public FlagTemplate withTransform(FlagTransform value) {
        return new FlagTemplate(imageId, value, facing, visible, redstoneRule, motionInputs);
    }

    public FlagTemplate withFacing(FlagFacing value) {
        return new FlagTemplate(imageId, transform, value, visible, redstoneRule, motionInputs);
    }

    public FlagTemplate withVisible(boolean value) {
        return new FlagTemplate(imageId, transform, facing, value, redstoneRule, motionInputs);
    }

    public FlagTemplate withRedstoneRule(FlagRedstoneRule value) {
        return new FlagTemplate(imageId, transform, facing, visible, value, motionInputs);
    }

    public FlagTemplate withMotionInputs(FlagConsoleInputs value) {
        return new FlagTemplate(imageId, transform, facing, visible, redstoneRule, value);
    }

    /** Writes properties into an existing record; identity and name are deliberately untouched. */
    public void applyTo(FlagRecord record) {
        record.setImageId(imageId);
        record.setTransform(transform);
        record.setFacingName(facing.name().toLowerCase(java.util.Locale.ROOT));
        record.setVisible(visible);
    }
}
