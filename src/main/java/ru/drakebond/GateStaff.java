package ru.drakebond;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import ru.drakebond.legacy.dragon.breed.DragonBreed;
import java.util.*;

public final class GateStaff extends Item {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Drakebond.ID);
    public static final RegistryObject<GateStaff> STAFF = ITEMS.register("gate_staff", GateStaff::new);
    private static final String LINK = "DrakebondLink";

    private GateStaff() { super(new Properties().stacksTo(1).rarity(Rarity.RARE)); }

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(GateStaff::creative);
    }

    private static void creative(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(STAFF.get());
    }

    static Component msg(String key, Object... args) {
        return Component.translatable("drakebond.gate." + key, args);
    }

    static void tip(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(msg(key, args).copy().withStyle(ChatFormatting.GOLD), true);
    }

    static UUID linked(ItemStack staff) {
        var link = staff.getTagElement(LINK);
        return link != null && link.hasUUID("Dragon") ? link.getUUID("Dragon") : null;
    }

    static void bind(ItemStack staff,EndDrake dragon) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Dragon", dragon.getUUID());
        if (dragon.hasCustomName()) tag.putString("Name", dragon.getName().getString());
        var breed=dragon.getBreed();
        var id=breed==null ? null : breed.id(dragon.level().registryAccess());
        if (id!=null) tag.putString("Breed",DragonBreed.getTranslationKey(id.toString()));
        staff.addTagElement(LINK, tag);
    }

    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof EndDrake dragon)) return InteractionResult.PASS;
        if (user instanceof ServerPlayer player && !player.isSpectator()) {
            if (!Drakebond.pet(dragon) || !dragon.isTamedFor(player)) {
                tip(player, "owner");
            } else {
                DragonIndex.of(player.serverLevel().getServer()).track(dragon);
                bind(stack,dragon);
                player.getInventory().setChanged();
                player.containerMenu.broadcastChanges();
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.85f,1.3f);
                tip(player,"bound",dragon.getName());
            }
        }
        return InteractionResult.sidedSuccess(user.level().isClientSide);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        var stack = user.getItemInHand(hand);
        if (user instanceof ServerPlayer player && !player.isSpectator()) {
            Gates.instance.request(player,stack);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        CompoundTag tag=stack.getTagElement(LINK);
        if (tag!=null && linked(stack)!=null) {
            var name = tag.contains("Name") ? Component.literal(tag.getString("Name"))
                    : tag.contains("Breed") ? Component.translatable(tag.getString("Breed")) : msg("dragon");
            lines.add(msg("link",name).copy().withStyle(ChatFormatting.AQUA));
            if (flag.isAdvanced()) lines.add(Component.literal(linked(stack).toString()).withStyle(ChatFormatting.DARK_GRAY));
        } else lines.add(msg("unbound").copy().withStyle(ChatFormatting.GOLD));
        lines.add(msg("command").copy().withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(msg("clear").copy().withStyle(ChatFormatting.GRAY));
        lines.add(msg("how_bind").copy().withStyle(ChatFormatting.GRAY));
        lines.add(msg("how_use").copy().withStyle(ChatFormatting.GRAY));
        lines.add(msg("only_elsewhere").copy().withStyle(ChatFormatting.DARK_AQUA));
    }
}
