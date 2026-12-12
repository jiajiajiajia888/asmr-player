package com.longjiahao.asmrplayer;

/** Layout choices based on available app space, in density-independent units. */
final class PlayerWindowLayout {
    enum Mode { COMPACT, CENTERED, SPLIT }

    static final int RAIL_WIDTH = 96;
    static final int PLAYER_MAX_WIDTH = 780;
    static final int LIST_MAX_WIDTH = 840;
    static final int DIALOG_MAX_WIDTH = 520;

    static Mode mode(int width, int height) {
        if (width >= 840 && height >= 480 && width > height) return Mode.SPLIT;
        return width >= 600 && height >= 480 ? Mode.CENTERED : Mode.COMPACT;
    }

    static int previewHeight(Mode mode, int width, int height) {
        int sixteenByNine = Math.max(0, width) * 9 / 16;
        if (mode == Mode.SPLIT) return Math.max(80, Math.min(sixteenByNine, height - 24));
        int limit = mode == Mode.CENTERED ? 400 : 260;
        return Math.max(80, Math.min(limit, Math.min(sixteenByNine, height * 42 / 100)));
    }

    private PlayerWindowLayout() {}
}
