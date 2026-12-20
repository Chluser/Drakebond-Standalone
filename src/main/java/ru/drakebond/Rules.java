package ru.drakebond;

/** Pure levelling rules; the client only previews these values. */
public final class Rules {
    /** 1.2 saves contain six combat ranks. The passive rank is appended, never inserted. */
    public static int[] abilityRanks(int[] saved){
        int[] ranks=java.util.Arrays.copyOf(saved,7);
        for(int i=0;i<ranks.length;i++)if(ranks[i]<0||ranks[i]>3)ranks[i]=0;
        return ranks;
    }
    public static int cargoRows(int rank){return rank>=1 && rank<=3 ? rank*3:0;}
    public static int cargoColumns(int rank){return rank==3?12:9;}
    public static int cargoSize(int rank){return cargoRows(rank)*cargoColumns(rank);}

    public static final int CAP = 50, RANKS = 10, SLOTS = 9;
    public static final int[] GATES = {10, 25, 40};
    public static final int MAX_XP = threshold(CAP);
    private Rules() {}
    public static final int FLIGHT_INTERVAL=200;
    // Preserve the fraction of the next award already earned under the old 100 m rate.
    public static double previousFlightProgress(double distance){ return (distance%100)*2; }
    public static int flightReward(double travelled){ return 3*(int)(travelled/FLIGHT_INTERVAL); }
    // Iterate weighted rotations, dropping any stat as soon as its ten ranks are filled.
    private static final int[][] ORDERS = {
        {0,2,5,0,1,5,4,0,3,5},
        {2,1,4,2,0,1,4,2,1,3},
        {3,4,2,3,1,3,4,0,2,3}
    };
    private static final int[][] PATHS = {{1,1,1},{2,1,2},{2,2,2}};
    public static int[] preset(int role,int level) {
        if(role<0||role>=ORDERS.length||level<1||level>CAP)throw new IllegalArgumentException();
        int[] r=new int[SLOTS];
        int[] order=ORDERS[role];
        for(int i=0,left=level;left>0;i++){
            int index=order[i%order.length];
            if(r[index]<RANKS){r[index]++;left--;}
        }
        for(int j=0;j<GATES.length;j++)if(level>=GATES[j])r[6+j]=PATHS[role][j];
        return r;
    }
    public static int threshold(int level) {
        int n = level - 1;
        return n * 30 + 5 * n * (n - 1) / 2;
    }
    public static int level(int xp) {
        int lo=1, hi=CAP;
        while(lo<hi) {
            int mid=(lo+hi+1)/2;
            if(xp>=threshold(mid))lo=mid; else hi=mid-1;
        }
        return lo;
    }
    public static int spent(int[] ranks) {
        int sum=0;
        for(int i=0;i<6;i++)sum+=ranks[i];
        return sum;
    }
    public static boolean valid(int[] ranks,int level) {
        if(ranks.length!=SLOTS || level<1 || level>CAP)return false;
        for(int i=0;i<6;i++)if(ranks[i]<0||ranks[i]>RANKS)return false;
        for(int j=0;j<3;j++)if(ranks[6+j]<0||ranks[6+j]>(level>=GATES[j]?2:0))return false;
        return spent(ranks)<=level;
    }
    public static int[] checked(int[] ranks,int level) {
        return valid(ranks,level)?ranks.clone():new int[SLOTS];
    }
    public static int reward(float health) {
        return 8+Math.min(92,Math.max(0,(int)(health/5)));
    }
    public static double air(int[] r) { return r[3]*.03+(r[7]==2?.15:0); }
    public static int critical(int[] r) { return r[5]*3; }
    public static double boost(int i,int[] r) {
        return switch(i) {
            case 0 -> r[0]; case 1 -> r[1]; case 2 -> 5*r[2]; case 3 -> air(r);
            case 4 -> r[4]*0.2; case 5 -> critical(r); default -> 0;
        };
    }
    public static boolean choices(int[] r,int level) {
        for(int j=0;j<3;j++)if(level>=GATES[j] && r[6+j]==0)return true;
        return false;
    }
}
