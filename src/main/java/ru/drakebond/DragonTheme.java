package ru.drakebond;

/** Immutable, client-side art direction. Slots in a save and the order of the
 * network enum are independent of the order of the paintings in the atlas. */
enum DragonTheme {
    CLASSIC(-1, 0xffffd78c, 0xff77ead6, 0xff38ac9d),
    FIRE    (0, 0xffffc173, 0xffff9960, 0xffce501e),
    ICE     (1, 0xffc7eeff, 0xff80caff, 0xff388ee2),
    WATER   (2, 0xff87f5ed, 0xff51dfda, 0xff109eaa),
    FOREST  (3, 0xffdbef83, 0xff99e67c, 0xff55a24a),
    GHOST   (4, 0xffa4ffd4, 0xff85f6c0, 0xff3ab189),
    NETHER  (5, 0xffffa695, 0xffff8993, 0xffd74153),
    AETHER  (6, 0xffffe39b, 0xffffd267, 0xffdc9233),
    END     (7, 0xffedbaff, 0xffd492ff, 0xff9a53dd);

    final int row, light, accent, progress, frame, divider, selected, hover, equipped,
            button, buttonRim, buttonHover, buttonShade, detail;

    DragonTheme(int row,int light,int accent,int progress){
        this.row=row;
        this.light=light;
        this.accent=accent;
        this.progress=progress;
        frame=mix(0xff141923,light,58);
        divider=mix(0xff181f2d,light,49);
        selected=mix(0xff162236,accent,14);
        hover=mix(0xff172335,accent,9);
        equipped=mix(0xff23354c,accent,49);
        button=mix(accent,progress,14);
        buttonRim=mix(accent,0xffffffff,49);
        buttonHover=mix(accent,0xffffffff,32);
        buttonShade=mix(0xff10192a,progress,85);
        detail=mix(0xff10192a,accent,7);
    }

    private static int mix(int a,int b,int percent){
        int color=0xff000000;
        for(int shift=0;shift<24;shift+=8){
            int x=(a>>>shift)&255,y=(b>>>shift)&255;
            color|=(x+(y-x)*percent/100)<<shift;
        }
        return color;
    }

    static DragonTheme of(School school){
        return switch(school){
            case EMBER -> FIRE;
            case RIME -> ICE;
            case TIDE -> WATER;
            case GROVE -> FOREST;
            case GHOST -> GHOST;
            case NETHER -> NETHER;
            case AETHER -> AETHER;
            case END -> END;
            case CLASSIC -> CLASSIC;
        };
    }
}
