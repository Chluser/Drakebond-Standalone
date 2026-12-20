package ru.drakebond;

import static ru.drakebond.DragonStrike.*;

/** Exercise the same direction gates and animation clock used on both logical sides. */
public final class DragonStrikeCheck {
    private static void check(boolean yes, String message) {
        if (!yes) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        for (int angle = -180; angle <= 180; angle++) {
            double dot = Math.cos(Math.toRadians(angle));
            for (DragonStrike attack : DragonStrike.values()) {
                boolean allowed = attack == TAIL ? Math.abs(angle) >= 160 : Math.abs(angle) <= 24;
                check(attack.aligned(dot) == allowed, attack + " facing " + angle);
            }
        }
        check(frame(0, 0, 0) == Frame.IDLE, "unsent state");
        for (long start : new long[]{0, 2137, 1L << 34}) {
            for (DragonStrike attack : DragonStrike.values()) {
                long code = attack.encode(start);
                check(frame(code, start - 1, .9f) == Frame.IDLE, "early playback");
                check(attack.interval > attack.windup + attack.recovery, "overlap");
                for (int i = 0; i < (attack.windup + attack.recovery) * 4; i++) {
                    var pose = frame(code, start + i / 4, (i % 4) * .25f);
                    check(pose.type() == attack, "wrong synced attack");
                    check(pose.weight() >= 0 && pose.weight() < 1.001f, "pose blend");
                    check(pose.jaw() >= 0 && pose.jaw() <= 1, "jaw limits");
                }
                long hit = start + attack.windup;
                var ready = frame(code, hit - 4, 0);
                var contact = frame(code, hit, 0);
                check(contact.wind() == 0 && contact.hit() == 1, "mistimed contact");
                if (attack == BITE) check(ready.jaw() > .8f && contact.jaw() < .3f, "jaw not snapping");
                if (attack == POUNCE) check(ready.rear() > .8f && contact.slam() == 1, "pounce");
                if (attack == TAIL) check(ready.whip(1) > 1 && contact.whip(1) == 0
                        && frame(code, hit + 3, 0).whip(1) < -1, "tail follow-through");
                check(frame(code, hit + attack.recovery, 0) == Frame.IDLE, "lingering animation");
            }
        }
        System.out.println("PASS pet melee: facing, windup, contact, recovery and late tracking");
    }
}
