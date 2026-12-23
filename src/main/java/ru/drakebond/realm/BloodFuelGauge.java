package ru.drakebond.realm;

import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

import static ru.drakebond.realm.DragonBlood.FUEL_TICKS;

/** 1.20.1 sends menu data as signed shorts. Only repair the client-side
 * furnace gauge, leaving the server's full-width burn counter untouched. */
public final class BloodFuelGauge implements ContainerListener {
    private static final BloodFuelGauge GAUGE=new BloodFuelGauge();

    private BloodFuelGauge(){}

    public static void update(AbstractFurnaceMenu menu){
        if(!(menu instanceof FurnaceMenu || menu instanceof BlastFurnaceMenu || menu instanceof SmokerMenu))return;
        int progress=menu.getLitProgress();
        if(progress>=0 && progress<=13 && (progress==0 || menu.isLit()))return;
        // A temporary listener receives the changed fields from the menu's
        // initial broadcast. No access transformer or extra network packet.
        menu.addSlotListener(GAUGE);
        menu.removeSlotListener(GAUGE);
    }

    @Override public void slotChanged(AbstractContainerMenu menu,int index,ItemStack stack){}

    @Override public void dataChanged(AbstractContainerMenu menu,int index,int value){
        if(index==1 && value==(short)FUEL_TICKS)menu.setData(1,FUEL_TICKS);
        if(index!=0)return;
        int left=value<0?Short.toUnsignedInt((short)value):value;
        if(left>FUEL_TICKS || left<=Short.MAX_VALUE)return;
        menu.setData(0,left);
        // After reloading an empty fuel slot vanilla may report a zero duration.
        if(((AbstractFurnaceMenu)menu).getLitProgress()>13)menu.setData(1,FUEL_TICKS);
    }
}
