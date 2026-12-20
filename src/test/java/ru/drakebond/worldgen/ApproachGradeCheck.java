package ru.drakebond.worldgen;

import java.util.Arrays;

public final class ApproachGradeCheck {
    private static final int SIZE = ApproachGrade.MAX_ROWS + 2;
    private static final int FLOOR = 72;

    public static void main(String[] args) {
        int[] ground = new int[SIZE], bank = new int[SIZE];
        boolean[] dry = new boolean[SIZE];
        Arrays.fill(ground, 67);
        Arrays.fill(bank, 67);
        Arrays.fill(dry, true);
        verify(FLOOR, ground, bank, dry, ApproachGrade.fit(FLOOR,ground,bank,dry), "flat land");

        for (int i=1;i<SIZE;i++) {
            ground[i] = 69 - i / 2;
            bank[i] = ground[i] + (i % 7 == 0 ? 1 : 0);
        }
        verify(FLOOR,ground,bank,dry,ApproachGrade.fit(FLOOR,ground,bank,dry),"lower slope with uneven sides");

        Arrays.fill(ground, 68); Arrays.fill(bank, 68);
        bank[3] = 73;
        require(ApproachGrade.fit(FLOOR,ground,bank,dry) == null, "must never cut a bank higher than the threshold");
        bank[3] = 68;
        Arrays.fill(dry, false);
        require(ApproachGrade.fit(FLOOR,ground,bank,dry) == null, "must reject a drowned landing");
        Arrays.fill(dry, true);
        Arrays.fill(ground, 54); Arrays.fill(bank, 54);
        require(ApproachGrade.fit(FLOOR,ground,bank,dry) == null, "must reject an unsupported high bridge");

        int accepted = 0;
        var random = new java.util.Random(2819);
        for (int trial = 0; trial < 400; trial++) {
            int level = 69;
            for (int i = 1; i < SIZE; i++) {
                level += random.nextInt(3) - 1;
                ground[i] = level;
                bank[i] = level + random.nextInt(2);
                dry[i] = random.nextInt(10) != 0;
            }
            int[] p = ApproachGrade.fit(FLOOR,ground,bank,dry);
            if (p != null) {
                verify(FLOOR,ground,bank,dry,p,"random profile " + trial);
                accepted++;
            }
        }
        require(accepted > 30, "unexpectedly few reachable sites");
        System.out.println("PASS approach: flat/slope/cliff/flood/unsupported + " + accepted + " deterministic accepted random grades");
    }

    private static void verify(int start,int[] center,int[] bank,boolean[] dry,int[] grade,String name) {
        require(grade != null, "no grade: "+name);
        require(grade[0] == start, "not flush with the threshold: "+name);
        int previous = start;
        for (int i = 0; i < grade.length; i++) {
            int h = grade[i];
            require(h <= previous && previous - h <= 1, "impassable rise: "+name);
            require(h >= (i == grade.length - 1 ? center[i+1] : bank[i+1]), "excavation: "+name);
            require(h - center[i+1] <= 14, "unsupported deck: "+name);
            previous = h;
        }
        int end = grade.length;
        require(previous == center[end] && dry[end] && dry[end+1], "not at a dry landing: "+name);
        require(center[end+1] >= previous && center[end+1] <= previous+1, "landing is a dead end: "+name);
    }

    private static void require(boolean good,String reason) {
        if (!good) throw new AssertionError(reason);
    }
}
