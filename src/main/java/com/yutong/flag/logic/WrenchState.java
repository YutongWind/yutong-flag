package com.yutong.flag.logic;

/**
 * Read-only debug status sent to the operator's client. Templates are snapshots;
 * operations still execute only on the server thread against freshly checked cores.
 */
public record WrenchState(int radius, FlagTemplate template, String sourceName, String pendingToken,
                          String pendingKind, int pendingCount, int pendingSkipped, int lineLength,
                          int undoCount, String noticeKey, String noticeArg, int noticeCount,
                          int noticeSkipped, int lastCount) {
    public WrenchState {
        template = template == null ? null : template.withImage(template.imageId());
        sourceName = sourceName == null ? "" : sourceName;
        pendingToken = pendingToken == null ? "" : pendingToken;
        pendingKind = pendingKind == null ? "" : pendingKind;
        noticeKey = noticeKey == null ? "" : noticeKey;
        noticeArg = noticeArg == null ? "" : noticeArg;
    }
}
