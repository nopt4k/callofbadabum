package com.bodycam.mod.item;

import com.bodycam.mod.client.renderer.BodycamDeployerRenderer;
import com.bodycam.mod.entity.BallisticTesterEntity;
import com.bodycam.mod.registry.ModEntities;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

/**
 * 100% 3D GeckoLib Ballistic Tester Deployer item (replaces flat 2D spawn egg!).
 */
public class TesterDeployerItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public TesterDeployerItem() {
        super(new Item.Properties().stacksTo(16));
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!ctx.getLevel().isClientSide && ctx.getLevel() instanceof ServerLevel level) {
            BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
            BallisticTesterEntity tester = ModEntities.BALLISTIC_TESTER.get().create(level);
            if (tester != null) {
                Player player = ctx.getPlayer();
                float yaw = player != null ? player.getYRot() + 180.0f : 0.0f;
                tester.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
                tester.setYBodyRot(yaw);
                tester.setYHeadRot(yaw);
                level.addFreshEntity(tester);
                level.playSound(null, pos, SoundEvents.ARMOR_STAND_PLACE, SoundSource.PLAYERS, 0.9f, 1.0f);
                if (player != null) {
                    player.displayClientMessage(Component.literal(
                            "§a[ТЕСТЕР] §fУстановлен 3D НПС-Тестировщик (1000 HP)! ПКМ — отчёт, Shift+ПКМ — сброс."), true);
                    if (!player.getAbilities().instabuild) {
                        ctx.getItemInHand().shrink(1);
                    }
                }
            }
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "deployer_controller", 2,
                state -> state.setAndContinue(RawAnimation.begin().thenLoop("idle"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BodycamDeployerRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new BodycamDeployerRenderer();
                }
                return this.renderer;
            }
        });
    }
}
