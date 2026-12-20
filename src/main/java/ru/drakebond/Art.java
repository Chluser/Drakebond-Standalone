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
    static final String[] KEYS={"blast","arcane","roar","flame","frost","grace","cargo"};
    static final String[] TITLE={"drakebond.ability.blast","drakebond.ability.arcane","drakebond.ability.roar","drakebond.ability.flame","drakebond.ability.frost","drakebond.ability.grace","drakebond.ability.cargo"};
    static final String[] FULL={"drakebond.ability_full.blast","drakebond.ability_full.arcane","drakebond.ability_full.roar","drakebond.ability_full.flame","drakebond.ability_full.frost","drakebond.ability_full.grace","drakebond.ability.cargo"};
    static final int[] TINT={0xffffaa59,0xffd69bff,0xffffdc87,0xffff7863,0xff7ddfff,0xff86f9be,0xffffbf72};
    static final String[] ROMAN={"—","I","II","III"};
    static int multiplier(int rank){return rank>=3?2:1;}
    static int range(int id,int rank){return (id==BLAST?72:id==ARC?64:id==FIRE||id==FROST?20:10)*multiplier(rank);}
    static int damage(int id,int rank){return (id==BLAST?14:id==ARC?10:id==FIRE?9:id==FROST?8:0)*multiplier(rank);}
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
    static Spec[] specs;
    static Config config;
    static boolean broken;
    static void load(){
        try{
            Path p=FMLPaths.CONFIGDIR.get().resolve("drakebond").resolve("abilities.json");
            Files.createDirectories(p.getParent());
            if(!Files.exists(p)){
                try(var in=Art.class.getResourceAsStream("/abilities.json")){Files.copy(Objects.requireNonNull(in),p);}
            }
            parse(Files.readString(p,StandardCharsets.UTF_8));
            broken=false;
        }catch(Exception e){
            LogUtils.getLogger().error("Drakebond: invalid config/drakebond/abilities.json, purchases disabled",e);
            try(var in=Art.class.getResourceAsStream("/abilities.json")){
                parse(new String(Objects.requireNonNull(in).readAllBytes(),StandardCharsets.UTF_8));
                config.breakBlocks=false;config.autoCast=false;broken=true;
            }catch(IOException failure){throw new UncheckedIOException(failure);}
        }
    }
    private static void parse(String s){
        Config c=new Gson().fromJson(s,Config.class);
        // An existing 1.2 pack may customize all six combat skills. Inherit just the new entry.
        if(!c.skills.containsKey(KEYS[CARGO])){
            try(var in=Art.class.getResourceAsStream("/abilities.json")){
                Config defaults=new Gson().fromJson(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8),Config.class);
                c.skills.put(KEYS[CARGO],defaults.skills.get(KEYS[CARGO]));
            }catch(IOException ex){throw new UncheckedIOException(ex);}
        }
        Spec[] defs=new Spec[N];
        for(int i=0;i<N;i++){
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
        config=c;specs=defs;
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
