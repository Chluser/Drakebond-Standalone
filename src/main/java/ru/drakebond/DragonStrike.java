package ru.drakebond;

import net.minecraft.util.Mth;

/** The server and animated model share the same attack clock, including late observers. */
public enum DragonStrike {
    BITE(9, 8, 22, .18),
    RAM(12, 10, 26, .95),
    POUNCE(16, 12, 33, .62),
    TAIL(11, 12, 26, 1.12);

    private static final DragonStrike[] ALL = values();
    public final int windup, recovery, interval;
    final double push;

    DragonStrike(int windup, int recovery, int interval, double push) {
        this.windup = windup;
        this.recovery = recovery;
        this.interval = interval;
        this.push = push;
    }

    /** Require a narrow cone, both before winding up and again at contact. */
    boolean aligned(double forwardDot) {
        return this == TAIL ? forwardDot <= Math.cos(Math.toRadians(160))
                            : forwardDot >= Math.cos(Math.toRadians(24));
    }

    long encode(long start) { return (start << 3) | (ordinal() + 1); }

    static Frame frame(long state, long now, float partial) {
        int id = (int)(state & 7) - 1;
        if (id < 0 || id >= ALL.length) return Frame.IDLE;
        DragonStrike type = ALL[id];
        float age = (now - (state >> 3)) + partial;
        if (age < 0 || age >= type.windup + type.recovery) return Frame.IDLE;
        float time = age - type.windup;
        float release = type == POUNCE ? 5 : 3;
        float wind = ease(age / (type.windup - release)) * ease(-time / release);
        float hit = ease((time + release) / release) * ease(1 - time / type.recovery);
        return new Frame(type, time, wind, hit);
    }

    static float ease(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    public record Frame(DragonStrike type, float time, float wind, float hit) {
        public static final Frame IDLE = new Frame(null, 0, 0, 0);
        public float weight() { return wind + hit; }
        public float rear() { return type == POUNCE ? wind : 0; }
        public float slam() { return type == POUNCE ? hit : 0; }
        public float jaw() {
            if (type == BITE) return .96f * ease((time + 9) / 5) * ease((1 - time) / 3);
            return type == POUNCE ? .4f * wind : .08f * weight();
        }
        public float whip(float segment) {
            if (type != TAIL) return 0;
            // Coil towards the left, pass through centre at contact, then follow through.
            float t = time + (1 - segment) * 1.2f;
            float coil = ease((time + 11) / 7) * ease(-t / 3);
            float follow = ease(t / 3) * ease((12 - time) / 9);
            return (.42f + .98f * segment) * (coil - .88f * follow);
        }
    }
}
