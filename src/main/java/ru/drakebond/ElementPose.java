package ru.drakebond;

import net.minecraft.util.Mth;
import static ru.drakebond.Art.*;

/** Pose channels for the same wind-up used by the server's cast timeline. */
public record ElementPose(float lift,float flare,float arch,float jaw,float recoil,float twist) {
    public static final ElementPose IDLE=new ElementPose(0,0,0,0,0,0);
    public boolean active(){return this!=IDLE;}
    static ElementPose sample(long state,long tick,float partial) {
        if(state==0)return IDLE;
        int id=(int)(state&255)-1;
        float age=(tick-(state>>8))+partial;
        float t=age-ElementRules.windup(id);
        if(age<0 || t>10)return IDLE;
        float draw=DragonStrike.ease(age/Math.max(1,ElementRules.windup(id)-2))*DragonStrike.ease(-t/3);
        float release=DragonStrike.ease((t+3)/3)*DragonStrike.ease(1-t/10);
        float open=DragonStrike.ease(age/4)*DragonStrike.ease((9-t)/6);
        float wave=Mth.sin(t*.62f)*release;
        return switch(id) {
            case DASH,DIVE -> new ElementPose(.13f*draw,-.91f*release+.72f*draw,.49f*draw-.31f*release,
                    .28f*open,-.33f*release,0);
            case ERUPT -> new ElementPose(.35f*draw-.16f*release,.99f*open,.56f*draw-.62f*release,
                    .6f*open,.19f*release,.08f*wave);
            case BLADE -> new ElementPose(.03f*draw,.97f*release,.22f*draw-.19f*release,
                    .43f*open,-.13f*release,.69f*draw-.53f*release);
            case ECHO,SEAL,CHAINS,BLINK,MIASMA,BOLT,ARC,BLAST -> new ElementPose(.06f*draw,.54f*open,
                    .56f*draw-.28f*release,.85f*open,.16f*release,.06f*wave);
            case VEIL,BASTION,DOUBLE -> new ElementPose(-.02f*draw,.61f*release,-.36f*draw+.31f*release,
                    .4f*open,.14f*wave,-.15f*wave);
            case FANG -> new ElementPose(0,.35f*open,.65f*draw-.42f*release,
                    .92f*open*DragonStrike.ease((5-t)/3),-.3f*release,.16f*draw);
            case TRAIL -> new ElementPose(-.06f*release,.86f*open,.32f*draw-.43f*release,.3f*open,-.24f*release,0);
            case LANCE, PRISON, ROOTS, SPORES, DEPTHS -> new ElementPose(0,.37f*open,.48f*draw-.23f*release,
                    .72f*open,.09f*release,.07f*wave);
            case MANTLE, SHELL, THORNS, DOME -> new ElementPose(.06f*draw,.69f*open,-.25f*draw+.26f*release,
                    .28f*open,.09f*wave,-.11f*wave);
            case WAVE, VORTEX, BLIZZARD -> new ElementPose(.1f*draw,.96f*open,.38f*draw-.25f*release,
                    .68f*open,.13f*release,.22f*wave);
            default -> new ElementPose(.15f*draw+.06f*release,.98f*open,.32f*draw+.4f*release,
                    .93f*open,.13f*wave,-.11f*wave);
        };
    }
}
