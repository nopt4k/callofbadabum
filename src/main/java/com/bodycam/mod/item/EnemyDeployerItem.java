package com.bodycam.mod.item;

import com.bodycam.mod.client.renderer.BodycamEnemyDeployerRenderer;
import com.bodycam.mod.entity.EnemyRole;
import com.bodycam.mod.entity.TacticalEnemyEntity;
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

public class EnemyDeployerItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final EnemyRole role;

    public EnemyDeployerItem(EnemyRole role) {
        super(new Item.Properties().stacksTo(16));
        this.role = role;
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    public EnemyRole getRole() {
        return role;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!ctx.getLevel().isClientSide && ctx.getLevel() instanceof ServerLevel level) {
            BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
            TacticalEnemyEntity enemy = ModEntities.TACTICAL_ENEMY.get().create(level);
            if (enemy != null) {
                Player player = ctx.getPlayer();
                float yaw = player != null ? player.getYRot() + 180.0f : 0.0f;
                enemy.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
                enemy.configureRole(role);
                level.addFreshEntity(enemy);
                level.playSound(null, pos, SoundEvents.ARMOR_STAND_PLACE, SoundSource.PLAYERS, 0.9f, 0.9f);
                if (player != null) {
                    player.displayClientMessage(Component.literal(
                            "§c[ПРОТИВНИК] §fРазвёрнут боец: §e" + role.displayNameRu), true);
                    if (!player.getAbilities().instabuild) {
                        ctx.getItemInHand().shrink(1);
                    }
                }
            }
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BodycamEnemyDeployerRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new BodycamEnemyDeployerRenderer();
                return renderer;
            }
        });
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "enemy_deployer_ctrl", 2,
                state -> state.setAndContinue(RawAnimation.begin().thenLoop("idle"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
