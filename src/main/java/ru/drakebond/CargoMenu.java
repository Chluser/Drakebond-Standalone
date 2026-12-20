package ru.drakebond;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.*;

import java.util.UUID;

/** The server owns every slot. The client receives the layout, then vanilla container updates. */
@Mod.EventBusSubscriber(modid=Drakebond.ID)
public final class CargoMenu extends AbstractContainerMenu {
    private static final String KEY="Cargo";
    private static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES,Drakebond.ID);
    static final RegistryObject<MenuType<CargoMenu>> TYPE=MENUS.register("cargo",()->IForgeMenuType.create(CargoMenu::client));
    static void register(IEventBus bus){MENUS.register(bus);}

    final UUID dragonId;
    final int rank,rows,columns,capacity,playerY;
    private final EndDrake dragon;
    private final SimpleContainer cargo;
    private boolean closing,updating,changed;

    private static CargoMenu client(int id,Inventory inventory,FriendlyByteBuf buf){
        return new CargoMenu(id,inventory,buf.readUUID(),buf.readUnsignedByte(),null);
    }

    private static boolean accessible(Player player,EndDrake d){
        return player.isAlive() && !player.isRemoved() && !player.isSpectator()
            && !d.isRemoved() && Drakebond.pet(d) && player.level()==d.level()
            && player.getUUID().equals(d.getOwnerUUID()) && d.isTamedFor(player)
            && (player.getVehicle()==d || player.distanceToSqr(d)<=144);
    }

    static void open(ServerPlayer player,EndDrake d){
        if(player.containerMenu!=player.inventoryMenu || !accessible(player,d))return;
        int rank=Sigils.ranks(Sigils.get(d))[Art.CARGO];
        if(rank<1)return;
        var provider=new SimpleMenuProvider((id,inv,p)->new CargoMenu(id,inv,d.getUUID(),rank,d),d.getName());
        NetworkHooks.openScreen(player,provider,buf->{buf.writeUUID(d.getUUID());buf.writeByte(rank);});
        player.playNotifySound(SoundEvents.CHEST_OPEN,SoundSource.PLAYERS,.48f,1.08f);
    }

    private static NonNullList<ItemStack> contents(EndDrake d){
        var items=NonNullList.withSize(Rules.cargoSize(3),ItemStack.EMPTY);
        ContainerHelper.loadAllItems(Drakebond.data(d).getCompound(KEY),items);
        return items;
    }

    private CargoMenu(int id,Inventory inv,UUID dragonId,int rank,EndDrake dragon){
        super(TYPE.get(),id);
        if(rank<1 || rank>3)throw new IllegalArgumentException("Invalid storage rank");
        this.rank=rank;this.dragonId=dragonId;this.dragon=dragon;
        rows=Rules.cargoRows(rank);columns=Rules.cargoColumns(rank);capacity=Rules.cargoSize(rank);
        cargo=new SimpleContainer(capacity);
        if(dragon!=null){
            var stacks=contents(dragon);
            for(int i=0;i<capacity;i++)cargo.setItem(i,stacks.get(i));
            cargo.addListener(c->{changed=true;if(!updating)flush();});
        }
        for(int i=0;i<capacity;i++)addSlot(new Slot(cargo,i,11+(i%columns)*18,33+(i/columns)*18));
        int left=11+(columns-9)*9;
        playerY=33+rows*18+17;
        for(int i=0;i<27;i++)addSlot(new Slot(inv,9+i,left+(i%9)*18,playerY+(i/9)*18));
        for(int i=0;i<9;i++)addSlot(new Slot(inv,i,left+i*18,playerY+58));
    }

    // Write through after the whole click, including swaps and shift-clicks. No open-menu cache
    // can overwrite a dead, unloaded or transferred dragon during a later close packet.
    private void flush(){
        if(!changed || closing || dragon==null || dragon.isRemoved() || !dragon.isAlive())return;
        changed=false;
        var data=Drakebond.data(dragon);
        if(cargo.isEmpty()){data.remove(KEY);return;}
        var stacks=NonNullList.withSize(capacity,ItemStack.EMPTY);
        for(int i=0;i<capacity;i++)stacks.set(i,cargo.getItem(i));
        data.put(KEY,ContainerHelper.saveAllItems(new CompoundTag(),stacks));
    }

    @Override public boolean stillValid(Player p){
        return !closing && (dragon==null || accessible(p,dragon)
            && Sigils.ranks(Sigils.get(dragon))[Art.CARGO]==rank);
    }

    @Override public void clicked(int index,int button,ClickType type,Player player){
        if(!stillValid(player) || index>=slots.size())return;
        updating=true;
        try{super.clicked(index,button,type,player);}
        finally{updating=false;flush();}
    }

    @Override public ItemStack quickMoveStack(Player player,int index){
        if(index<0 || index>=slots.size() || !stillValid(player))return ItemStack.EMPTY;
        Slot slot=slots.get(index);
        if(!slot.hasItem())return ItemStack.EMPTY;
        ItemStack stack=slot.getItem(),before=stack.copy();
        boolean moved=index<capacity ? moveItemStackTo(stack,capacity,slots.size(),true)
                                     : moveItemStackTo(stack,0,capacity,false);
        if(!moved || stack.getCount()==before.getCount())return ItemStack.EMPTY;
        if(stack.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(player,stack);
        return before;
    }

    @Override public void removed(Player player){
        if(closing)return;
        closing=true;
        super.removed(player);
        if(player instanceof ServerPlayer p && !p.isRemoved())
            p.playNotifySound(SoundEvents.CHEST_CLOSE,SoundSource.PLAYERS,.4f,1.02f);
    }

    @SubscribeEvent public static void drop(LivingDropsEvent event){
        if(!(event.getEntity() instanceof EndDrake d) || d.level().isClientSide
                || !d.getPersistentData().getCompound(Drakebond.KEY).contains(KEY,10))return;
        var items=contents(d);
        Drakebond.data(d).remove(KEY);
        for(var stack:items)if(!stack.isEmpty()){
            var drop=new ItemEntity(d.level(),d.getX(),d.getY()+.5,d.getZ(),stack);
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
        }
    }
}
