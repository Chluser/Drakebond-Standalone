package ru.drakebond;

import static ru.drakebond.L10n.tr;

import java.util.*;
import net.minecraft.world.item.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLPaths;
import java.nio.file.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import com.google.gson.*;
import com.mojang.logging.LogUtils;

final class Art {
    static final int BLAST=0,ARC=1,ROAR=2,FIRE=3,FROST=4,GRACE=5,CARGO=6,N=7;
    static final int FANG=7,TRAIL=8,MANTLE=9,METEOR=10,PHOENIX=11,
        LANCE=12,PRISON=13,SHELL=14,BLIZZARD=15,ZERO=16,JET=17,VORTEX=18,WAVE=19,
        CLEANSE=20,DOME=21,DEPTHS=22,ROOTS=23,SPORES=24,GUARDS=25,THORNS=26,TREE=27,
        LEECH=28,VEIL=29,DREAD=30,DOUBLE=31,ECHO=32,ARMY=33,
        ERUPT=34,CHAINS=35,WITHER=36,BASTION=37,RIFT=38,
        BOLT=39,BLADE=40,DASH=41,DIVE=42,TEMPEST=43,
        BLINK=44,MIASMA=45,GRAVITY=46,SEAL=47,COLLAPSE=48,COUNT=49;
    static final String[] KEYS={"blast","arcane","roar","flame","frost","grace","cargo",
        "fang","trail","mantle","meteor","phoenix","lance","prison","shell","blizzard","zero",
        "jet","vortex","wave","cleanse","dome","depths","roots","spores","guards","thorns","tree",
        "leech","veil","dread","double","echo","army","erupt","chains","wither","bastion","rift",
        "bolt","blade","dash","dive","tempest","blink","miasma","gravity","seal","collapse"};
    static final String[] TITLE=new String[COUNT],FULL=new String[COUNT];
    static {
        for(int i=0;i<COUNT;i++){
            TITLE[i]="drakebond.ability."+KEYS[i];
            FULL[i]=i==CARGO?TITLE[i]:"drakebond.ability_full."+KEYS[i];
        }
    }
    static final int[] TINT={0xffffaa59,0xffd69bff,0xffffdc87,0xffff7863,0xff7ddfff,0xff86f9be,0xffffbf72,
        0xffffa054,0xffffc05b,0xffff845a,0xfffc9367,0xffffd66b,
        0xff88dbff,0xffa8bbff,0xff8ef3ff,0xffa6d7ff,0xffd4fbff,
        0xff5fe2ff,0xff79adff,0xff62ffe9,0xff78f2da,0xffa4edff,0xff819fff,
        0xffc7ea77,0xffa3e663,0xfff1c376,0xff8fd792,0xffc5fc81,
        0xff75ffdc,0xffa4efee,0xffbd9af6,0xff8ae5ff,0xffd49aff,0xff64e8ca,
        0xffff812a,0xffffbd48,0xff67e8dc,0xffe6af92,0xffff4c26,
        0xff95dfff,0xffedfcff,0xffb0f4ff,0xffffd66b,0xffaabaff,
        0xffb49aff,0xffff73cf,0xffa78cff,0xffffa7ff,0xffd773ff};
    static final String[] ROMAN={"—","I","II","III"};
    static int multiplier(int rank){return rank>=3?2:1;}
    static int range(int id,int rank){
        return switch(id){
            case BLAST -> 72; case ARC -> 64;
            case FIRE,FROST,JET -> 20;
            case FANG -> 9; case TRAIL -> 12; case MANTLE -> 5; case METEOR -> 28; case PHOENIX -> 11;
            case LANCE -> 26; case PRISON -> 18; case BLIZZARD -> 24; case ZERO -> 12;
            case VORTEX -> 22; case WAVE -> 16; case CLEANSE -> 8; case DOME -> 6; case DEPTHS -> 20;
            case ROOTS -> 16; case SPORES -> 20; case TREE -> 15;
            case LEECH -> 22; case VEIL -> 5; case DREAD -> 11; case DOUBLE -> 20; case ECHO -> 30; case ARMY -> 18;
            case ERUPT -> 18; case CHAINS -> 22; case WITHER -> 20; case BASTION -> 7; case RIFT -> 26;
            case BOLT -> 26; case BLADE -> 24; case DASH -> 18; case DIVE -> 30; case TEMPEST -> 13;
            case BLINK -> 22; case MIASMA -> 28; case GRAVITY -> 22; case SEAL -> 28; case COLLAPSE -> 26;
            default -> 10;
        }*multiplier(rank);
    }
    // One flat bonus per cast and target. Multi-hit skills share it across their pulses.
    static final int IMPACT=12;
    static int damage(int id,int rank){return id==CARGO?0:baseDamage(id,rank)+IMPACT;}
    static int baseDamage(int id,int rank){
        return switch(id) {
            case BLAST -> 14; case ARC,FANG,METEOR,DEPTHS -> 10; case FIRE,LANCE -> 9;
            case FROST,WAVE,PHOENIX,LEECH,WITHER,BLADE -> 8; case JET,DASH,BLINK,RIFT,SEAL -> 6; case ZERO,COLLAPSE -> 14;
            case BOLT -> 9; case ERUPT,GRAVITY -> 10; case DIVE -> 12;
            case CHAINS,MIASMA -> 4; case DOUBLE,ARMY -> 3; case TEMPEST -> 5;
            case TRAIL,MANTLE,ROOTS,BLIZZARD -> 2; default -> 0;
        }*multiplier(rank);
    }
    static double speed(int id,int rank){return (id==BLAST?1.35:.85)*multiplier(rank);}
    static int blastRadius(int rank){return 4*multiplier(rank);}
    static double width(int rank){return 1.8*multiplier(rank);}
    static int rest(int id,int rank,int base){return base*20;}
    static String desc(int id,int rank,boolean breaks){
        int m=multiplier(rank),n=range(id,rank),d=damage(id,rank);
        return switch(id){
            case BLAST -> tr("drakebond.effect.blast", n,d,4*m,tr(breaks ? "drakebond.blocks.on" : "drakebond.blocks.off"));
            case ARC -> tr("drakebond.effect.arcane", n,d,ROMAN[m],120*m,20*m);
            case ROAR -> tr("drakebond.effect.roar", n,m==1?"IV":"VIII",ROMAN[m],20*m);
            case FIRE -> tr("drakebond.effect.flame", n,d,5*m);
            case CARGO -> tr("drakebond.effect.cargo");
            case FROST -> tr("drakebond.effect.frost", n,d,m==1?"III":"VI",8*m,4*m);
            default -> tr("drakebond.effect.grace", n,m==1?"II":"IV",10*m);
        };
    }
    record Cost(String key,int count){
        boolean tag(){return key.startsWith("#");}
        ResourceLocation id(){return ResourceLocation.tryParse(tag()?key.substring(1):key);}
        boolean matches(ItemStack stack){
            return !stack.isEmpty() && !stack.hasTag() && (tag()?stack.is(TagKey.create(Registries.ITEM,id())):stack.is(ForgeRegistries.ITEMS.getValue(id())));
        }
        Item example(){
            if(!tag())return ForgeRegistries.ITEMS.getValue(id());
            var items=ForgeRegistries.ITEMS.tags().getTag(TagKey.create(Registries.ITEM,id())).iterator();
            return items.hasNext()?items.next():Items.BARRIER;
        }
    }
    record Tier(int level,List<Cost> cost){}
    record Spec(int seconds,List<Tier> tiers){}
    static final class Config {
        boolean breakBlocks=true,autoBreakBlocks=true,friendlyFire=false,hurtOtherPlayers=false,autoCast=true;
        Map<String,Entry> skills;
    }
    static final class Entry {
        int[] levels;
        int cooldown;
        List<LinkedHashMap<String,Integer>> recipes;
    }
    static Spec[] specs, elemental;
    static Spec spec(EndDrake d,int id){
        return School.of(d)==School.CLASSIC || id==CARGO ? specs[id] : elemental[id];
    }
    static Config config;
    static boolean broken;
    static void load(){
        try{
            Path p=FMLPaths.CONFIGDIR.get().resolve("drakebond").resolve("abilities.json");
            Files.createDirectories(p.getParent());
            if(!Files.exists(p)){
                try(var in=Art.class.getResourceAsStream("/abilities.json")){Files.copy(Objects.requireNonNull(in),p);}
            }
            Path extra=p.resolveSibling("breed_abilities.json");
            if(!Files.exists(extra)){
                try(var in=Art.class.getResourceAsStream("/breed_abilities.json")){Files.copy(Objects.requireNonNull(in),extra);}
            }
            Path realms=p.resolveSibling("otherworld_abilities.json");
            if(!Files.exists(realms)){
                try(var in=Art.class.getResourceAsStream("/otherworld_abilities.json")){Files.copy(Objects.requireNonNull(in),realms);}
            }
            parse(Files.readString(p,StandardCharsets.UTF_8),Files.readString(extra,StandardCharsets.UTF_8),
                    Files.readString(realms,StandardCharsets.UTF_8));
            broken=false;
        }catch(Exception e){
            LogUtils.getLogger().error("Drakebond: invalid ability configuration, purchases disabled",e);
            try(var in=Art.class.getResourceAsStream("/abilities.json");var extra=Art.class.getResourceAsStream("/breed_abilities.json");
                    var realms=Art.class.getResourceAsStream("/otherworld_abilities.json")){
                parse(new String(Objects.requireNonNull(in).readAllBytes(),StandardCharsets.UTF_8),
                    new String(Objects.requireNonNull(extra).readAllBytes(),StandardCharsets.UTF_8),
                    new String(Objects.requireNonNull(realms).readAllBytes(),StandardCharsets.UTF_8));
                config.breakBlocks=false;config.autoCast=false;broken=true;
            }catch(IOException failure){throw new UncheckedIOException(failure);}
        }
    }
    private static void parse(String s,String breeds,String realms){
        Config c=new Gson().fromJson(s,Config.class);
        // An existing 1.2 pack may customize all six combat skills. Inherit just the new entry.
        if(!c.skills.containsKey(KEYS[CARGO])){
            try(var in=Art.class.getResourceAsStream("/abilities.json")){
                Config defaults=new Gson().fromJson(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8),Config.class);
                c.skills.put(KEYS[CARGO],defaults.skills.get(KEYS[CARGO]));
            }catch(IOException ex){throw new UncheckedIOException(ex);}
        }
        var old=definitions(c,false);
        Config specialized=new Gson().fromJson(breeds,Config.class);
        Config other=new Gson().fromJson(realms,Config.class);
        for(int i=0;i<COUNT;i++)if(i<FIRE||i>=LEECH)specialized.skills.put(KEYS[i],other.skills.get(KEYS[i]));
        var next=definitions(specialized,true);
        specs=old;elemental=next;config=c;
    }
    private static Spec[] definitions(Config c,boolean specialized){
        Spec[] defs=new Spec[COUNT];
        for(int i=0;i<COUNT;i++){
            if(specialized ? i==CARGO : i>=N)continue;
            Entry a=Objects.requireNonNull(c.skills.get(KEYS[i]),KEYS[i]);
            if((i!=CARGO&&(a.cooldown<1||a.cooldown>600))||a.levels.length!=3||a.recipes.size()!=3)throw new IllegalArgumentException(KEYS[i]);
            List<Tier> levels=new ArrayList<>();
            for(int j=0;j<3;j++){
                if(a.levels[j]<1||a.levels[j]>50||j>0&&a.levels[j]<a.levels[j-1])throw new IllegalArgumentException("Invalid level "+KEYS[i]);
                List<Cost> list=new ArrayList<>();
                for(var entry:a.recipes.get(j).entrySet()){
                    Cost cost=new Cost(entry.getKey(),entry.getValue());
                    if(cost.count<1||cost.count>64||cost.key.length()>120||cost.id()==null||
                        (!cost.tag()&&(!ForgeRegistries.ITEMS.containsKey(cost.id())||cost.example()==Items.AIR)))throw new IllegalArgumentException(cost.key);
                    list.add(cost);
                }
                if(list.isEmpty()||list.size()>3)throw new IllegalArgumentException("Use 1..3 ingredients per rank");
                list.sort(Comparator.comparing(Cost::tag));
                levels.add(new Tier(a.levels[j],List.copyOf(list)));
            }
            defs[i]=new Spec(i==CARGO?0:a.cooldown,List.copyOf(levels));
        }
        return defs;
    }
    /** Allocate each stack unit once, even for recipes with overlapping item tags. */
    static final class Payment {
        final ServerPlayer p;
        final List<Cost> costs;
        final boolean[][] fits;
        final int[][] reserved;
        final int[] available,used,have;
        final Item[] samples;
        boolean enough=true;
        Payment(ServerPlayer player,List<Cost> costs){
            this.costs=costs;p=player;
            var bag=p.getInventory().items;
            int k=costs.size(),n=bag.size();
            reserved=new int[k][n];fits=new boolean[k][n];
            available=new int[n];used=new int[n];have=new int[k];samples=new Item[k];
            for(int i=0;i<k;i++){
                var c=costs.get(i);
                samples[i]=c.example();
                for(int j=0;j<n;j++){
                    var st=bag.get(j); available[j]=st.getCount();
                    if(fits[i][j]=c.matches(st))samples[i]=st.getItem();
                }
            }
            for(int i=0;i<k;i++){
                for(int unit=0;unit<costs.get(i).count;unit++){
                    if(!take(i,new boolean[k])){enough=false;break;}
                    have[i]++;
                }
            }
        }
        boolean take(int i,boolean[] visited){
            if(visited[i])return false;
            visited[i]=true;
            for(int j=0;j<available.length;j++)if(fits[i][j]&&used[j]<available[j]){
                reserved[i][j]++;used[j]++;return true;
            }
            for(int j=0;j<available.length;j++)if(fits[i][j]){
                for(int z=0;z<costs.size();z++)if(reserved[z][j]>0 && take(z,visited)){
                    reserved[z][j]--;reserved[i][j]++;return true;
                }
            }
            return false;
        }
        boolean pay(){
            if(!enough)return false;
            var inv=p.getInventory();
            for(int j=0;j<used.length;j++)if(used[j]>0){
                if(inv.items.get(j).getCount()<used[j])return false;
                for(int z=0;z<costs.size();z++)if(reserved[z][j]>0&&!costs.get(z).matches(inv.items.get(j)))return false;
            }
            for(int j=0;j<used.length;j++)if(used[j]>0)inv.items.get(j).shrink(used[j]);
            inv.setChanged();p.containerMenu.broadcastChanges();
            return true;
        }
    }
}
