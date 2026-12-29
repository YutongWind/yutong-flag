package com.yutong.flag.logic;

/** One validated batch step. Only the payload relevant to its kind is used. */
public record FlagBatchOperation(FlagBatchKind kind, String imageId, FlagTemplate template, FlagTransform transform,
                                 FlagConsoleInputs inputs, FlagRedstoneRule redstoneRule, FlagFacing facing,
                                 float waveAmplitude, FlagSymmetry symmetry) {
    public FlagBatchOperation {
        if (kind == null) { throw new IllegalArgumentException("kind"); }
        imageId = imageId == null ? "" : imageId;
        inputs = inputs == null ? FlagConsoleInputs.DEFAULT : inputs;
        redstoneRule = redstoneRule == null ? FlagRedstoneRule.NONE : redstoneRule;
        facing = facing == null ? FlagFacing.NORTH : facing;
        symmetry = symmetry == null ? FlagSymmetry.NONE : symmetry;
    }

    private static FlagBatchOperation base(FlagBatchKind kind) {
        return new FlagBatchOperation(kind, "", null, null, FlagConsoleInputs.DEFAULT, FlagRedstoneRule.NONE,
                FlagFacing.NORTH, 0.0F, FlagSymmetry.NONE);
    }

    public static FlagBatchOperation image(String id) { return new FlagBatchOperation(FlagBatchKind.IMAGE, id, null, null, FlagConsoleInputs.DEFAULT, FlagRedstoneRule.NONE, FlagFacing.NORTH, 0.0F, FlagSymmetry.NONE); }
    public static FlagBatchOperation show() { return base(FlagBatchKind.SHOW); }
    public static FlagBatchOperation hide() { return base(FlagBatchKind.HIDE); }
    public static FlagBatchOperation stop() { return base(FlagBatchKind.STOP); }
    public static FlagBatchOperation reset() { return base(FlagBatchKind.RESET); }
    public static FlagBatchOperation move(boolean up, FlagConsoleInputs value) { return new FlagBatchOperation(up ? FlagBatchKind.MOVE_UP : FlagBatchKind.MOVE_DOWN, "", null, null, value, FlagRedstoneRule.NONE, FlagFacing.NORTH, 0.0F, FlagSymmetry.NONE); }
    public static FlagBatchOperation template(FlagTemplate value) { return new FlagBatchOperation(FlagBatchKind.TEMPLATE, "", value, null, FlagConsoleInputs.DEFAULT, FlagRedstoneRule.NONE, FlagFacing.NORTH, 0.0F, FlagSymmetry.NONE); }
    public static FlagBatchOperation transform(FlagTransform value) { return new FlagBatchOperation(FlagBatchKind.TRANSFORM, "", null, value, FlagConsoleInputs.DEFAULT, FlagRedstoneRule.NONE, FlagFacing.NORTH, 0.0F, FlagSymmetry.NONE); }
    public static FlagBatchOperation animation(FlagTransform value, FlagConsoleInputs motion) { return new FlagBatchOperation(FlagBatchKind.ANIMATION, "", new FlagTemplate("", value, FlagFacing.NORTH, false, FlagRedstoneRule.NONE, motion), null, FlagConsoleInputs.DEFAULT, FlagRedstoneRule.NONE, FlagFacing.NORTH, 0.0F, FlagSymmetry.NONE); }
    public static FlagBatchOperation wave(float value) { return new FlagBatchOperation(FlagBatchKind.WAVE, "", null, null, FlagConsoleInputs.DEFAULT, FlagRedstoneRule.NONE, FlagFacing.NORTH, value, FlagSymmetry.NONE); }
    public static FlagBatchOperation symmetry(FlagSymmetry value) { return new FlagBatchOperation(FlagBatchKind.SYMMETRY, "", null, null, FlagConsoleInputs.DEFAULT, FlagRedstoneRule.NONE, FlagFacing.NORTH, 0.0F, value); }
    public static FlagBatchOperation facing(FlagFacing value) { return new FlagBatchOperation(FlagBatchKind.FACING, "", null, null, FlagConsoleInputs.DEFAULT, FlagRedstoneRule.NONE, value, 0.0F, FlagSymmetry.NONE); }
    public static FlagBatchOperation motionInputs(FlagConsoleInputs value) { return new FlagBatchOperation(FlagBatchKind.MOTION_INPUTS, "", null, null, value, FlagRedstoneRule.NONE, FlagFacing.NORTH, 0.0F, FlagSymmetry.NONE); }
    public static FlagBatchOperation redstone(FlagRedstoneRule value) { return new FlagBatchOperation(FlagBatchKind.REDSTONE, "", null, null, FlagConsoleInputs.DEFAULT, value, FlagFacing.NORTH, 0.0F, FlagSymmetry.NONE); }

    /** True for live movement actions, which do not rewrite persistent appearance or inputs. */
    public boolean isMotionAction() {
        return kind == FlagBatchKind.MOVE_UP || kind == FlagBatchKind.MOVE_DOWN
                || kind == FlagBatchKind.STOP || kind == FlagBatchKind.RESET;
    }

    /** Pure property transition used by the service and by regression tests. */
    public FlagTemplate applyTo(FlagTemplate current) {
        return switch (kind) {
            case IMAGE -> current.withImage(imageId)
                    .withVisible(FlagVisibility.afterImageApplication(current.visible(), imageId, true));
            case SHOW -> current.withVisible(true);
            case HIDE -> current.withVisible(false);
            case TEMPLATE -> template;
            case TRANSFORM -> current.withTransform(transform);
            case ANIMATION -> current.withTransform(current.transform()
                            .withWaveAmplitude(template.transform().waveAmplitude())
                            .withSymmetry(template.transform().symmetry()))
                    .withMotionInputs(template.motionInputs());
            case WAVE -> current.withTransform(current.transform().withWaveAmplitude(waveAmplitude));
            case SYMMETRY -> current.withTransform(current.transform().withSymmetry(symmetry));
            case FACING -> current.withFacing(facing);
            case MOTION_INPUTS -> current.withMotionInputs(inputs);
            case REDSTONE -> current.withRedstoneRule(redstoneRule);
            case MOVE_UP, MOVE_DOWN, STOP, RESET -> current;
        };
    }
}
