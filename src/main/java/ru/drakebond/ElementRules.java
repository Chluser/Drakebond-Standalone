package ru.drakebond;

import static ru.drakebond.Art.*;

/** All lengths in blocks, all times in ticks. Caps keep area overlap and control finite. */
final class ElementRules {
    private ElementRules() {}
    static int duration(int spell,int rank){
        boolean master=rank==3;
        return switch(spell){
            case TRAIL -> master?90:60;
            case MANTLE -> master?140:100;
            case SHELL,THORNS -> master?240:160;
            case BLIZZARD,SPORES -> master?160:120;
            case PRISON -> master?80:50;
            case VORTEX -> master?120:80;
            case DOME -> master?260:180;
            case DEPTHS -> 48;
            case ROOTS -> master?80:50;
            case GUARDS -> master?500:340;
            case TREE -> master?600:400;
            case VEIL,BASTION,CHAINS -> master?200:120;
            case DREAD -> master?140:80;
            case DOUBLE -> master?320:200;
            case ECHO -> master?140:100;
            case ARMY -> master?360:240;
            case WITHER -> master?120:80;
            case RIFT -> master?160:100;
            case TEMPEST -> master?280:160;
            case BLINK -> master?120:80;
            case MIASMA -> master?140:100;
            case GRAVITY -> master?45:30;
            case SEAL -> 70;
            case COLLAPSE -> master?100:75;
            default -> 20;
        };
    }
    static double radius(int spell,int rank,boolean wet){
        boolean master=rank==3;
        return switch(spell){
            case BLIZZARD -> master?9:6;
            case VORTEX -> (master?8:5)*(wet?1.4:1);
            case SPORES -> master?7:5;
            case METEOR -> master?4.5:3;
            case ROOTS -> master?6:4;
            case TREE -> master?11:8;
            case FANG -> master?4.5:3;
            case DOME -> master?9:6;
            case SHELL -> master?7:5;
            case ERUPT -> master?3:2;
            case CHAINS -> master?2:3;
            case RIFT -> master?7:5;
            case BOLT -> master?9:6;
            case BLADE -> master?3.5:2.4;
            case DASH -> master?3:2;
            case DIVE -> master?6:4;
            case MIASMA -> master?6:4;
            case GRAVITY -> master?8:5;
            case COLLAPSE -> master?10:7;
            default -> range(spell,rank);
        };
    }
    static int windup(int spell){
        return switch(spell){
            case FIRE,FROST,JET,WITHER,LEECH -> BreathPose.WINDUP;
            case DASH,BLINK,VEIL -> 3;
            case ARMY,RIFT,COLLAPSE,TEMPEST -> 13;
            case BLADE,DIVE,ERUPT,DREAD,GRAVITY -> 9;
            case ARC,BLAST,ROAR -> 1;
            case FANG,TRAIL -> 5;
            case METEOR,TREE,PHOENIX,ZERO,GUARDS -> 14;
            case LANCE,WAVE,PRISON,DEPTHS -> 9;
            default -> 6;
        };
    }
}
