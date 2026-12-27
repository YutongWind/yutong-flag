package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ProbeLogFormatTest {
    @Test
    void clientWindowFormatsAllFourLodBucketsWithoutShiftingFollowingFields() {
        String line = ProbeLogFormat.clientWindow(
                5.00D, 301L, 60.2D, 16.67D, 134.56D, 4L, 2L, 1L, 100L,
                301L, 3.245D, 12.345D, 7L, 15.5D, 13.0D, 9L, 2L, 1L, 3L,
                11L, 22L, 33L, 44L,
                5L, 4L, 2304L, 1.234D, 6.789D,
                17L, 3L, 2L, 19L, 6L, 0.456D, 1.234D);
        assertEquals(
                "client window=5.00s frames=301 fps=60.2 frameAvg=16.67ms frameMax=134.56ms "
                        + "slow>=33/50/100ms=4/2/1 gameTicks=100 | farPass calls=301 avg=3.245ms max=12.345ms drawnFlags=7 "
                        + "| farScene statesPerFrame=15.5 trackedPerFrame=13.0 placed=9 missingTexture=2 skippedTracked=1 "
                        + "outsideRange=3 lod1/2/4/8=11/22/33/44 | near calls=5 drawn=4 triangles=2304 avgMesh=1.234ms maxMesh=6.789ms "
                        + "| net viewRx=17 removeRx=3 settingsRx=2 imageChunksRx=19 texturesUploaded=6 imageWorkAvg=0.456ms max=1.234ms",
                line);
    }

    @Test
    void clientEnvironmentStillFormatsTheFirstWindowLine() {
        assertEquals(
                "client window=5.00s connection=remote mods=[embeddium=0.3.31+mc1.20.1,oculus=1.8.0] "
                        + "effectiveFarLimit=128 loadedViews=0 renderer=[NVIDIA Corporation / GeForce RTX 4060 / 4.6.0]",
                ProbeLogFormat.clientEnvironment(5.00D, "remote", "embeddium=0.3.31+mc1.20.1,oculus=1.8.0",
                        128, 0, "NVIDIA Corporation / GeForce RTX 4060 / 4.6.0"));
    }

    @Test
    void serverWindowKeepsTickAndTrafficCountsInTheirLabeledFields() {
        assertEquals(
                "server window=5.04s dedicated=true players=1 directoryEntries=0 maxRenderDistance=128 "
                        + "tickIntervals=100 tickRate=19.9 tickGapAvg=49.99ms tickGapMax=177.90ms slowGap>=60/100/250ms=3/3/0 "
                        + "tickWorkCalls=100 tickWorkAvg=13.530ms tickWorkMax=175.796ms "
                        + "viewTx upserts=17 removals=3 imageRequests=19 imageChunks=6 imageBytes=123456",
                ProbeLogFormat.serverWindow(5.04D, true, 1, 0, 128, 100L, 19.9D, 49.99D, 177.90D,
                        3L, 3L, 0L, 100L, 13.530D, 175.796D, 17L, 3L, 19L, 6L, 123456L));
    }
}
