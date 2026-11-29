package com.hbm.items.weapon.sedna;

import com.hbm.blocks.bomb.DetonatableBlock;
import com.hbm.entity.projectile.BulletBaseMK4;
import com.hbm.entity.projectile.BulletBeamBase;
import com.hbm.interfaces.NotableComments;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.items.ItemEnums.CasingType;
import com.hbm.items.NtmItems;
import com.hbm.items.weapon.sedna.factory.ConfettiUtil;
import com.hbm.items.weapon.sedna.factory.GunFactory.Ammo;
import com.hbm.items.weapon.sedna.factory.GunFactory.AmmoSecret;
import com.hbm.particle.SpentCasing;
import com.hbm.registry.NtmDamageTypes;
import com.hbm.registry.NtmSoundEvents;
import com.hbm.util.BobMathUtil;
import com.hbm.util.DamageResistanceHandler.DamageClass;
import com.hbm.util.EntityDamageUtil;
import com.hbm.util.SoundUtils;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

@NotableComments
public class BulletConfig implements Cloneable {
    public static List<BulletConfig> configs = new ArrayList<>();
    private static final Map<String, BulletConfig> byName = new HashMap<>();

    /** Runtime index into {@link #configs}, only for entity sync; saved data uses the name */
    public int id;
    private String name;

    private Supplier<ComparableStack> ammoSupplier;
    private Supplier<ItemStack> casingItemSupplier;
    private @Nullable ComparableStack ammo;
    private @Nullable ItemStack casingItem;
    public int casingAmount;
    /** How much ammo is added to a standard mag when loading one item */
    public int ammoReloadCount = 1;
    public float velocity = 10F;
    public float spread = 0F;
    public float wear = 1F;
    public int projectilesMin = 1;
    public int projectilesMax = 1;
    public ProjectileType pType = ProjectileType.BULLET;

    public float damageMult = 1.0F;
    public float armorThresholdNegation = 0.0F;
    public float armorPiercingPercent = 0.0F;
    public float knockbackMult = 0.1F;
    public float headshotMult = 1.25F;

    public DamageClass dmgClass = DamageClass.PHYSICAL;

    public float ricochetAngle = 5F;
    public int maxRicochetCount = 2;
    /** Whether damage dealt to an entity is subtracted from the projectile's damage on penetration */
    public boolean damageFalloffByPen = true;

    public Consumer<Entity> onUpdate;
    public BiConsumer<BulletBaseMK4, HitResult> onImpact;
    public BiConsumer<BulletBeamBase, HitResult> onImpactBeam; //fuck fuck fuck fuck i should have used a better base class here god dammit
    public BiConsumer<BulletBaseMK4, BlockHitResult> onRicochet = LAMBDA_STANDARD_RICOCHET;
    public BiConsumer<BulletBaseMK4, EntityHitResult> onEntityHit = LAMBDA_STANDARD_ENTITY_HIT;

    public double gravity = 0;
    public int expires = 30;
    public boolean impactsEntities = true;
    public boolean doesPenetrate = false;
    /** Whether projectiles ignore blocks entirely */
    public boolean isSpectral = false;

    public boolean blackPowder = false;
    public boolean renderRotations = true;
    public SpentCasing casing;
    public BiConsumer<BulletBaseMK4, Float> renderer;
    public BiConsumer<BulletBeamBase, Float> rendererBeam;

    /** The name is what guns save in their stacks, so it has to stay the same however the creation order changes */
    public BulletConfig(String name) {
        this.register(name);
    }

    private void register(String name) {
        if(name == null || name.isEmpty()) throw new IllegalArgumentException("A bullet config needs a name");
        if(byName.containsKey(name)) throw new IllegalStateException("Duplicate bullet config name: " + name);
        this.name = name;
        this.id = configs.size();
        configs.add(this);
        byName.put(name, this);
    }

    public String getName() { return this.name; }

    @Nullable
    public static BulletConfig getByName(String name) { return byName.get(name); }

    public BulletConfig setBeam() {														this.pType = ProjectileType.BEAM; return this; }
    public BulletConfig setChunkloading() {												this.pType = ProjectileType.BULLET_CHUNKLOADING; return this; }
    public BulletConfig setItem(Supplier<ComparableStack> supplier) {					this.ammoSupplier = supplier; return this; }
    public BulletConfig setItem(Holder<Item> ammo) {									return this.setItem(() -> new ComparableStack(ammo.value())); }
    public BulletConfig setItem(Ammo ammo) {										    return this.setItem(() -> new ComparableStack(NtmItems.AMMO_STANDARD.get(), 1, ammo)); }
    public BulletConfig setItem(AmmoSecret ammo) {									    return this.setItem(() -> new ComparableStack(NtmItems.AMMO_SECRET.get(), 1, ammo)); }
    public BulletConfig setCasing(Supplier<ItemStack> supplier, int amount) {		    this.casingItemSupplier = supplier; this.casingAmount = amount; return this; }
    public BulletConfig setCasing(CasingType type, int amount) {		                return this.setCasing(() -> MetaHelper.newStack(NtmItems.CASING, type), amount); }
    public BulletConfig setReloadCount(int ammoReloadCount) {							this.ammoReloadCount = ammoReloadCount; return this; }
    public BulletConfig setVel(float velocity) {										this.velocity = velocity; return this; }
    public BulletConfig setSpread(float spread) {										this.spread = spread; return this; }
    public BulletConfig setWear(float wear) {											this.wear = wear; return this; }
    public BulletConfig setProjectiles(int amount) {									this.projectilesMin = this.projectilesMax = amount; return this; }
    public BulletConfig setProjectiles(int min, int max) {								this.projectilesMin = min; this.projectilesMax = max; return this; }
    public BulletConfig setDamage(float damageMult) {									this.damageMult = damageMult; return this; }
    public BulletConfig setThresholdNegation(float armorThresholdNegation) {			this.armorThresholdNegation = armorThresholdNegation; return this; }
    public BulletConfig setArmorPiercing(float armorPiercingPercent) {					this.armorPiercingPercent = armorPiercingPercent; return this; }
    public BulletConfig setKnockback(float knockbackMult) {								this.knockbackMult = knockbackMult; return this; }
    public BulletConfig setHeadshot(float headshotMult) {								this.headshotMult = headshotMult; return this; }
    public BulletConfig setupDamageClass(DamageClass clazz) {							this.dmgClass = clazz; return this; }
    public BulletConfig setRicochetAngle(float angle) {									this.ricochetAngle = angle; return this; }
    public BulletConfig setRicochetCount(int count) {									this.maxRicochetCount = count; return this; }
    public BulletConfig setDamageFalloffByPen(boolean falloff) {						this.damageFalloffByPen = falloff; return this; }
    public BulletConfig setGrav(double gravity) {										this.gravity = gravity; return this; }
    public BulletConfig setLife(int expires) {											this.expires = expires; return this; }
    public BulletConfig setImpactsEntities(boolean impact) {							this.impactsEntities = impact; return this; }
    public BulletConfig setDoesPenetrate(boolean pen) {									this.doesPenetrate = pen; return this; }
    public BulletConfig setSpectral(boolean spectral) {									this.isSpectral = spectral; return this; }
    public BulletConfig setBlackPowder(boolean bp) {									this.blackPowder = bp; return this; }
    public BulletConfig setRenderRotations(boolean rot) {								this.renderRotations = rot; return this; }
    public BulletConfig setCasing(SpentCasing casing) {									this.casing = casing; return this; }

    public BulletConfig setRenderer(BiConsumer<BulletBaseMK4, Float> renderer) {		this.renderer = renderer; return this; }
    public BulletConfig setRendererBeam(BiConsumer<BulletBeamBase, Float> renderer) {	this.rendererBeam = renderer; return this; }

    public BulletConfig setOnUpdate(Consumer<Entity> lambda) {										this.onUpdate = lambda; return this; }
    public BulletConfig setOnRicochet(BiConsumer<BulletBaseMK4, BlockHitResult> lambda) {		    this.onRicochet = lambda; return this; }
    public BulletConfig setOnImpact(BiConsumer<BulletBaseMK4, HitResult> lambda) {			        this.onImpact = lambda; return this; }
    public BulletConfig setOnBeamImpact(BiConsumer<BulletBeamBase, HitResult> lambda) {	            this.onImpactBeam = lambda; return this; }
    public BulletConfig setOnEntityHit(BiConsumer<BulletBaseMK4, EntityHitResult> lambda) {		    this.onEntityHit = lambda; return this; }

    public ComparableStack getAmmo() {
        if(this.ammoSupplier == null) return null;
        if(this.ammo == null) this.ammo = this.ammoSupplier.get();
        return ammo;
    }
    public ItemStack getCasingItem() {
        if(this.casingItemSupplier == null) return null;
        if(this.casingItem == null) this.casingItem = this.casingItemSupplier.get();
        return casingItem;
    }

    public enum ProjectileType {
        BULLET,
        BULLET_CHUNKLOADING,
        BEAM
    }

    public static DamageSource getDamage(Level level, @Nullable Entity projectile, @Nullable Entity shooter, DamageClass dmgClass) {

        ResourceKey<DamageType> damageType = switch(dmgClass) {
            case PHYSICAL ->    NtmDamageTypes.PHYSICAL;
            case FIRE ->        NtmDamageTypes.FIRE;
            case EXPLOSION ->   NtmDamageTypes.EXPLOSION;
            case ELECTRIC ->    NtmDamageTypes.ELECTRIC;
            case LASER ->       NtmDamageTypes.LASER;
            case MICROWAVE ->   NtmDamageTypes.MICROWAVE;
            case SUBATOMIC ->   NtmDamageTypes.SUBATOMIC;
            case OTHER ->       NtmDamageTypes.OTHER;
        };

        return new SednaDamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(damageType), projectile, shooter);
    }

    /** Death messages follow the original DamageSourceSednaWithAttacker/NoAttacker: the shooter's name when there is one; a shooter holding a renamed weapon keeps vanilla's .item form */
    private static class SednaDamageSource extends DamageSource {

        public SednaDamageSource(Holder<DamageType> type, @Nullable Entity projectile, @Nullable Entity shooter) { super(type, projectile, shooter); }

        @Override
        public Component getLocalizedDeathMessage(LivingEntity died) {
            String key = "death.attack." + this.getMsgId();
            Entity shooter = this.getEntity();
            if(shooter == null) return Component.translatable(key, died.getDisplayName());
            if(shooter instanceof LivingEntity living && living.getMainHandItem().has(DataComponents.CUSTOM_NAME)) return super.getLocalizedDeathMessage(died);
            return Component.translatable(key + ".player", died.getDisplayName(), shooter.getDisplayName());
        }
    }

    public static BiConsumer<BulletBaseMK4, BlockHitResult> LAMBDA_STANDARD_RICOCHET = (bullet, bhr) -> {

        BlockState state = bullet.level.getBlockState(bhr.getBlockPos());
        if(state.getBlock() instanceof DetonatableBlock db) db.onShot(bullet.level, bhr.getBlockPos());

        Direction dir = bhr.getDirection();
        Vec3 face = new Vec3(dir.getStepX(), dir.getStepY(), dir.getStepZ());
        Vec3 vel = new Vec3(bullet.deltaMovement.x, bullet.deltaMovement.y, bullet.deltaMovement.z).normalize();

        double angle = Math.abs(BobMathUtil.getCrossAngle(vel, face) - 90);

        if(angle <= bullet.config.ricochetAngle) {
            bullet.ricochets++;
            if(bullet.ricochets > bullet.config.maxRicochetCount) {
                bullet.setPos(bhr.getLocation());
                bullet.discard();
            }
            switch(bhr.getDirection()) {
                case DOWN, UP -> bullet.deltaMovement = new Vec3(bullet.deltaMovement.x, bullet.deltaMovement.y * -1, bullet.deltaMovement.z);
                case NORTH, SOUTH -> bullet.deltaMovement = new Vec3(bullet.deltaMovement.x, bullet.deltaMovement.y, bullet.deltaMovement.z * -1);
                case WEST, EAST -> bullet.deltaMovement = new Vec3(bullet.deltaMovement.x * -1, bullet.deltaMovement.y, bullet.deltaMovement.z);
            }
            SoundUtils.playAtEntity(bullet, NtmSoundEvents.RICOCHET.get(), SoundSource.BLOCKS, 0.25F, 1.0F);
            bullet.setPos(bhr.getLocation());
            //send a teleport so the ricochet is more accurate instead of the interp smoothing fucking everything up
            if(bullet.level instanceof ServerLevel serverLevel) serverLevel.getChunkSource().broadcast(bullet, new ClientboundTeleportEntityPacket(bullet));
        } else {
            bullet.setPos(bhr.getLocation());
            bullet.discard();
        }
    };

    public static BiConsumer<BulletBaseMK4, EntityHitResult> LAMBDA_STANDARD_ENTITY_HIT = (bullet, ehr) -> {

        Entity entity = ehr.getEntity();

        if(entity instanceof LivingEntity living && living.isDeadOrDying()) return;

        DamageSource source = getDamage(bullet.level, bullet, bullet.getOwner(), bullet.config.dmgClass);
        float intendedDamage = bullet.damage;
        Vec3 hitLocation = ehr.getLocation();

        if(entity instanceof LivingEntity living) {
            double head = living.getBbHeight() - living.getEyeHeight();

            if(living.isAlive() && hitLocation.y > (living.position.y + living.getBbHeight() - head * 2)) {
                intendedDamage *= bullet.config.headshotMult;
            }
        } else {
            EntityDamageUtil.hurtIgnoreIFrame(entity, source, bullet.damage);
            return;
        }

        float prevHealth = living.getHealth();

        EntityDamageUtil.hurtNT(living, source, intendedDamage, true, true, bullet.config.knockbackMult, bullet.config.armorThresholdNegation, bullet.config.armorPiercingPercent);

        float newHealth = living.getHealth();

        if(bullet.config.damageFalloffByPen) bullet.damage -= Math.max(prevHealth - newHealth, 0) * 0.5;
        if(!bullet.doesPenetrate() || bullet.damage < 0) {
            bullet.setPos(hitLocation);
            bullet.discard();
        }

        if(!living.isAlive()) ConfettiUtil.createConfetti(living, bullet.config.dmgClass);
    };

    /** The copy is registered as a config of its own under the given name */
    public BulletConfig clone(String name) {
        try {
            BulletConfig clone = (BulletConfig) super.clone();
            clone.register(name);
            return clone;
        } catch(CloneNotSupportedException e) {
            throw new IllegalStateException(e);
        }
    }
}
