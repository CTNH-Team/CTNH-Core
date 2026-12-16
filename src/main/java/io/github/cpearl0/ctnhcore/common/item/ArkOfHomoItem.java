package io.github.cpearl0.ctnhcore.common.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import com.ctnhlang.Key;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;

import java.util.List;
import java.util.function.Consumer;

public class ArkOfHomoItem extends PickaxeItem {

    static final int MAX_CHARGE = 16;
    private static final String CHARGE_TAG = "ArkOfHomoCharge";
    private static final String TOOLTIP = "item.ctnhcore.ark_of_homo.tooltip.";

    @Key(TOOLTIP + "combo")
    @CN("按住左键连斩五段；最后一段掷出跟随准星的剑刃。")
    @EN("Hold Attack for five strikes. The final strike throws a blade that follows your aim.")
    static Lang combo;

    @Key(TOOLTIP + "snap")
    @CN("飞刃在外时松开左键，引发爆炸剪击。")
    @EN("Release Attack while the blade is out to snap it shut in an explosive cut.")
    static Lang snap;

    @Key(TOOLTIP + "parry")
    @CN("无充能时右键向前剪击。命中敌人可招架并短暂无敌，挡下的弹幕伤害暂时降低 %s 点。")
    @EN("Use with no charge to parry. Parrying a foe grants brief immunity; guarded projectiles deal %s less damage briefly.")
    static Lang parry;

    @Key(TOOLTIP + "empower")
    @CN("招架成功获得 %s 层充能，每次连斩消耗一层以强化攻击。")
    @EN("A successful parry grants %s charges. Each combo strike spends one to deal extra damage.")
    static Lang empower;

    @Key(TOOLTIP + "rift")
    @CN("有充能时右键消耗全部充能，开启时空撕裂。超过 %s 层且按住前进时会向裂隙冲刺。")
    @EN("Use with charge to spend it all on a rift. Hold Forward with more than %s charges to dash into it.")
    static Lang rift;

    @Key(TOOLTIP + "sneak")
    @CN("蹲下时不触发战技，可使用原版交互。")
    @EN("Sneak to use vanilla interactions without activating combat skills.")
    static Lang sneak;

    @Key(TOOLTIP + "charge")
    @CN("充能：%s")
    @EN("Charge: %s")
    static Lang charge;

    private static final Tier CUSTOM_TIER = new Tier() {

        @Override
        public int getUses() {
            return 114514;
        }

        @Override
        public float getSpeed() {
            return 100.0f;
        }

        @Override
        public float getAttackDamageBonus() {
            return 1595.0f;
        }

        @Override
        public int getLevel() {
            return 9;
        }

        @Override
        public int getEnchantmentValue() {
            return 15;
        }

        @Override
        public @NotNull Ingredient getRepairIngredient() {
            return Ingredient.EMPTY;
        }
    };

    public ArkOfHomoItem(Properties properties) {
        super(CUSTOM_TIER, 0, -2.4f, properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {

            @Override
            public boolean applyForgeHandTransform(
                                                   com.mojang.blaze3d.vertex.PoseStack poseStack,
                                                   net.minecraft.client.player.LocalPlayer player,
                                                   net.minecraft.world.entity.HumanoidArm arm,
                                                   ItemStack stack,
                                                   float partialTick,
                                                   float equipProgress,
                                                   float swingProgress) {
                return io.github.cpearl0.ctnhcore.client.renderer.ArkOfHomoFxClient
                        .applyFirstPersonBladePose(poseStack, player, arm, stack, equipProgress);
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(combo.translate().withStyle(ChatFormatting.GOLD));
        tooltip.add(snap.translate().withStyle(ChatFormatting.GOLD));
        tooltip.add(parry.translate(ArkOfHomoCombat.PROJECTILE_REDUCTION).withStyle(ChatFormatting.AQUA));
        tooltip.add(empower.translate(MAX_CHARGE).withStyle(ChatFormatting.AQUA));
        tooltip.add(rift.translate(ArkOfHomoCombat.DASH_THRESHOLD).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(sneak.translate().withStyle(ChatFormatting.GRAY));
        tooltip.add(charge.translate(getCharge(stack) + " / " + MAX_CHARGE).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getCharge(stack) > 0 || super.isBarVisible(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int charges = getCharge(stack);
        return charges > 0 ? Math.round(13.0f * charges / MAX_CHARGE) : super.getBarWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        if (getCharge(stack) <= 0) return super.getBarColor(stack);
        // The rainbow charge meter drifts like the Ark's inventory blades in the original design.
        float hue = ((System.currentTimeMillis() % 6000L) / 6000f + getCharge(stack) * 0.045f) % 1f;
        return Mth.hsvToRgb(hue, 0.62f, 1f) & 0xFFFFFF;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return getCharge(stack) > 0 || super.isFoil(stack);
    }

    public static int getCharge(ItemStack stack) {
        var tag = stack.getTag();
        return tag == null ? 0 : Math.max(0, Math.min(MAX_CHARGE, tag.getInt(CHARGE_TAG)));
    }

    static void setCharge(ItemStack stack, int charges) {
        if (charges <= 0) {
            stack.removeTagKey(CHARGE_TAG);
        } else {
            stack.getOrCreateTag().putInt(CHARGE_TAG, Math.min(MAX_CHARGE, charges));
        }
    }
}
