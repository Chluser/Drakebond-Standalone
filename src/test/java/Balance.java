import ru.drakebond.Rules;
import java.util.*;
class Balance{
    static int checks;
    static void expect(boolean v){checks++; if(!v)throw new AssertionError();}
    public static void main(String[] args) {
        expect(Rules.level(-1)==1 && Rules.level(Integer.MAX_VALUE)==50);
        expect(Rules.MAX_XP==7350);
        for(int x=0;x<=Rules.MAX_XP;x++){
            int l=Rules.level(x);
            expect(l>=1 && l<=50 && Rules.threshold(l)<=x && (l==50 || x<Rules.threshold(l+1)));
        }
        for(int l=1;l<=50;l++){
            for(int role=0;role<3;role++){
                int[] test=Rules.preset(role,l);
                expect(Rules.valid(test,l)&&Rules.spent(test)==l&&!Rules.choices(test,l));
            }
            int[] r=new int[9];
            for(int i=0;i<l;i++)r[i/10]++;
            expect(Rules.valid(r,l));
            r[5]++;expect(!Rules.valid(r,l));r[5]--;
            for(int i=0;i<3;i++)for(int n=-1;n<=4;n++){
                r[6+i]=n;expect(Rules.valid(r,l)==(n==0|| n>0&&n<=2&&l>=Rules.GATES[i]));r[6+i]=0;
            }
        }
        expect(!Rules.valid(new int[8],50));expect(!Rules.valid(new int[10],50));
        int[] ranks={1,0,1,-1,0,0,0,0,0};
        expect(!Rules.valid(ranks,50));ranks[3]=11;expect(!Rules.valid(ranks,50));
        int[] max={10,0,10,10,10,10,1,2,1};
        expect(Rules.valid(max,50));expect(Rules.critical(max)==30);
        expect(Math.abs(Rules.air(max)-.45)<.00001);
        expect(Rules.reward(20)==12 && Rules.reward(10000)==100);
        for(int i=0;i<1000;i++)expect(Rules.flightReward(i)==3*(i/200));
        expect(Rules.previousFlightProgress(350)==100);
        expect(Rules.previousFlightProgress(200)==0);
        expect(Rules.flightReward(199.99)==0 && Rules.flightReward(200)==3);
        int[] old={1,3,2,2,2,2};
        int[] upgraded=Rules.abilityRanks(old);
        expect(Arrays.equals(upgraded,new int[]{1,3,2,2,2,2,0}));
        upgraded[6]=3;
        expect(Arrays.equals(Rules.abilityRanks(upgraded),upgraded));
        expect(Arrays.equals(Rules.abilityRanks(new int[]{-1,4,0,1,2,3,5}),new int[]{0,0,0,1,2,3,0}));
        expect(Rules.cargoSize(0)==0 && Rules.cargoSize(4)==0);
        for(int rank=1;rank<=3;rank++){
            expect(Rules.cargoRows(rank)==3*rank);
            expect(Rules.cargoColumns(rank)==(rank==3?12:9));
            expect(Rules.cargoSize(rank)==new int[]{0,27,54,108}[rank]);
        }
        System.out.println("PASS "+checks);
    }
}
