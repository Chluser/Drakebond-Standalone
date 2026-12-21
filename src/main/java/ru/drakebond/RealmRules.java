package ru.drakebond;

import static ru.drakebond.Art.*;

/** All bonuses are per activation. A shared record also covers a whole summoned pack. */
final class RealmRules {
    private RealmRules() {}
    static int limit(int art,int rank) {
        return switch(art) {
            case BOLT -> rank==3?7:4;
            case ARMY -> rank==3?5:3;
            case RIFT -> rank==3?3:2;
            case COLLAPSE -> rank==3?10:6;
            default -> 1;
        };
    }
    static float reduction(int art,int rank) {
        return art==BASTION?(rank==3?.75f:.55f):(rank==3?.65f:.4f);
    }
    static float echo(int rank,float damage) {
        return IMPACT+Math.min(rank==3?60:30,Math.max(0,damage)*(rank==3?.55f:.30f));
    }
    static float wave(int rank,float blocked) {
        return IMPACT+Math.min(18*multiplier(rank),Math.max(0,blocked)*.65f);
    }
    static float momentum(int rank,double speed) {
        return damage(BLADE,rank)+(float)Math.min(7*multiplier(rank),Math.max(0,speed)*6);
    }
    static float dive(int rank,double descent) {
        return damage(DIVE,rank)+(float)Math.min(14*multiplier(rank),Math.max(0,descent)*.8);
    }
    static float seal(int rank,double gap) {
        return damage(SEAL,rank)+(float)Math.min(12*multiplier(rank),Math.max(0,gap)*1.5);
    }
    static int collapse(int rank,int count) {
        return damage(COLLAPSE,rank)+Math.min(limit(COLLAPSE,rank),Math.max(0,count))*3;
    }
    static float bolt(int rank,boolean wet,boolean flying) {
        return damage(BOLT,rank)*(wet||flying?1.25f:1f);
    }
    static double boost(int rank) {return rank==3?.24:.14;}
    static int swarmTime(int art,int rank) {
        return art==RIFT?(rank==3?280:180):ElementRules.duration(art,rank);
    }
}
