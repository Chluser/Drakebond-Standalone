package ru.drakebond;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

import static ru.drakebond.L10n.tr;

/** Each client binds physical inputs to positions. A dragon only saves the
 * abilities occupying those positions, never the owner's hardware settings. */
final class AbilityKeys {
    private AbilityKeys(){}
    private static final IKeyConflictContext MOUNTED=new IKeyConflictContext(){
        @Override public boolean isActive(){
            var mc=Minecraft.getInstance();
            return mc!=null&&mc.screen==null&&mc.player!=null&&mc.player.getVehicle() instanceof EndDrake d
                    && d.getControllingPassenger()==mc.player;
        }
        @Override public boolean conflicts(IKeyConflictContext other){return other==this;}
    };
    private static final KeyMapping[] keys={
        binding(1,GLFW.GLFW_MOUSE_BUTTON_LEFT),
        binding(2,GLFW.GLFW_MOUSE_BUTTON_RIGHT),
        binding(3,GLFW.GLFW_MOUSE_BUTTON_MIDDLE)
    };

    private static KeyMapping binding(int number,int button){
        return new KeyMapping("key.drakebond.slot_"+number,MOUNTED,InputConstants.Type.MOUSE,button,"category.drakebond");
    }
    static void register(RegisterKeyMappingsEvent event){
        for(KeyMapping mapping:keys)event.register(mapping);
    }
    static boolean bound(int slot){return !keys[slot].isUnbound();}
    static String label(int slot){
        KeyMapping mapping=keys[slot];
        if(mapping.isUnbound())return tr("drakebond.bind.none");
        if(mapping.getKeyModifier()==KeyModifier.NONE && mapping.getKey().getType()==InputConstants.Type.MOUSE){
            return switch(mapping.getKey().getValue()){
                case GLFW.GLFW_MOUSE_BUTTON_LEFT -> tr("drakebond.key.primary");
                case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> tr("drakebond.key.secondary");
                case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> tr("drakebond.key.middle");
                default -> tr("drakebond.key.mouse",mapping.getKey().getValue()+1);
            };
        }
        return mapping.getTranslatedKeyMessage().getString();
    }
    static boolean staffUses(int slot,Minecraft mc){
        return bound(slot) && mc.options.keyAttack.isActiveAndMatches(keys[slot].getKey());
    }
    static int match(InputConstants.Key input,Sigils.Bar bar){
        int plain=-1;
        for(int i=0;i<keys.length;i++){
            KeyMapping mapping=keys[i];
            if(mapping.isUnbound() || !mapping.getKey().equals(input) || !bar.slots()[i].usable())continue;
            // A Forge modifier wins over an unmodified binding of the same key.
            if(mapping.getKeyModifier()!=KeyModifier.NONE){
                if(mapping.isActiveAndMatches(input))return i;
            }else if(plain<0)plain=i;
        }
        return plain;
    }
    static boolean bind(Minecraft mc,int slot,InputConstants.Key input){
        var target=keys[slot];
        boolean swapped=false;
        if(!input.equals(InputConstants.UNKNOWN)){
            for(var key:keys){
                if(key!=target && key.getKeyModifier()==KeyModifier.NONE && key.getKey().equals(input)){
                    key.setKeyModifierAndCode(target.getKeyModifier(),target.getKey());
                    swapped=true;
                    break;
                }
            }
        }
        target.setKeyModifierAndCode(KeyModifier.NONE,input);
        for(var key:keys){
            key.setDown(false);
            while(key.consumeClick()){}
        }
        KeyMapping.resetMapping();
        mc.options.save();
        return swapped;
    }
}
