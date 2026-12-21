package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import ru.drakebond.worldgen.CrownSearch;

import java.util.*;

public final class CrownLocator extends Item {
    private static final String ID="crown_locator";
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Drakebond.ID);
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Drakebond.ID);
    public static final RegistryObject<CrownLocator> ITEM=ITEMS.register(ID,CrownLocator::new);
    static final RegistryObject<EntityType<CrownSignal>> SIGNAL=TYPES.register(ID,
            ()->EntityType.Builder.<CrownSignal>of(CrownSignal::new,MobCategory.MISC)
                    .sized(.25f,.25f).clientTrackingRange(6).updateInterval(2).noSummon()
                    .build(Drakebond.ID+":"+ID));

    private CrownLocator(){super(new Properties().stacksTo(16));}

    @Override public void appendHoverText(ItemStack stack,Level world,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("drakebond.locator.usage").withStyle(net.minecraft.ChatFormatting.GRAY));
        lines.add(Component.translatable("drakebond.locator.chance").withStyle(net.minecraft.ChatFormatting.GOLD));
    }

    static void register(IEventBus bus){
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)e.accept(ITEM.get());
        });
        MinecraftForge.EVENT_BUS.addListener(CrownLocator::tick);
    }

    private record Request(UUID player,InteractionHand hand,ItemStack held,Deque<ChunkPos> candidates,long started) {}
    private static final class Searches {
        final CrownSearch index=new CrownSearch();
        final Queue<Request> queue=new ArrayDeque<>();
    }
    private static final Map<ServerLevel,Searches> SEARCHES=new WeakHashMap<>();

    @Override public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand){
        ItemStack stack=user.getItemInHand(hand);
        if(user.isSpectator()||user.getCooldowns().isOnCooldown(this))return InteractionResultHolder.fail(stack);
        if(world.dimension()!=Level.OVERWORLD){
            if(!world.isClientSide)user.displayClientMessage(Component.translatable("drakebond.locator.overworld"),true);
            return InteractionResultHolder.fail(stack);
        }
        if(world instanceof ServerLevel level){
            Searches searches=SEARCHES.computeIfAbsent(level,k->new Searches());
            if(searches.queue.stream().noneMatch(r->r.player.equals(user.getUUID()))){
                var candidates=CrownSearch.candidates(level,user.blockPosition());
                searches.queue.add(new Request(user.getUUID(),hand,stack,candidates,level.getGameTime()));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack,world.isClientSide);
    }

    // Searches share the level's cache. Cancel on a hand swap or dimension change.
    private static void tick(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level))return;
        Searches searches=SEARCHES.get(level);
        if(searches==null || searches.queue.isEmpty())return;
        Request r=searches.queue.remove();
        if(!(level.getPlayerByUUID(r.player) instanceof ServerPlayer player) || !player.isAlive()
                || player.isSpectator() || player.getItemInHand(r.hand)!=r.held || !r.held.is(ITEM.get()))return;
        BlockPos target=searches.index.next(level,r.candidates);
        long elapsed=level.getGameTime()-r.started;
        if(target!=null){
            if(elapsed>=6)player.displayClientMessage(Component.empty(),true);
            boolean creative=player.getAbilities().instabuild;
            CrownSignal signal=new CrownSignal(SIGNAL.get(),level);
            signal.launch(player.getEyePosition().add(0,-.15,0),target,r.held,creative);
            if(!level.addFreshEntity(signal))return;
            if(!creative)r.held.shrink(1);
            player.getCooldowns().addCooldown(ITEM.get(),20);
            player.awardStat(Stats.ITEM_USED.get(ITEM.get()));
            level.gameEvent(player,GameEvent.PROJECTILE_SHOOT,player.position());
            level.playSound(null,player,SoundEvents.ENDER_EYE_LAUNCH,SoundSource.PLAYERS,.8f,1.05f);
        }else if(!r.candidates.isEmpty()){
            if(elapsed%40==6)player.displayClientMessage(Component.translatable("drakebond.locator.search"),true);
            searches.queue.add(r);
        }else{
            player.displayClientMessage(Component.translatable("drakebond.locator.missing"),true);
        }
    }
}
