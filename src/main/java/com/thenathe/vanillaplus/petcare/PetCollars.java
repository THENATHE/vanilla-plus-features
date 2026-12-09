package com.thenathe.vanillaplus.petcare;

import com.mojang.serialization.Dynamic;
import com.mojang.serialization.MapCodec;
import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Pet collars. A tamed pet that dies leaves a collar where it fell, and the collar used on a charged respawn anchor in
 * the Nether spends one charge and brings the pet back beside the anchor, whole and at full health. Every tamed pet
 * with an owner leaves one; with "every tamed pet leaves a collar" switched off, only pets wearing a crafted collar do.
 *
 * <p>Wearing a collar is an entity tag on the pet. A dying pet that leaves a collar is saved, exactly as it was, in the
 * server's saved data ({@link FallenPets}); its armour, saddle, chest and everything it carried stay with it instead
 * of dropping, and it drops no loot or experience. The collar only points at that record, and the record is removed
 * before the pet comes back, so no collar, copy or replacement can bring a pet back twice, and a lost collar loses
 * nothing: {@code /collar replace} makes a new one.
 */
public final class PetCollars {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    public static final String COLLAR_TAG = "vanilla_plus_features.collar";
    static final int HINT_INTERVAL_TICKS = 10;
    static final double HINT_REACH = 8;
    private static final ResourceConditionType<RecipeSwitch> RECIPE_CONDITION = ResourceConditionType.create(
            Identifier.fromNamespaceAndPath("vanilla_plus_features", "pet_collars_enabled"), MapCodec.unit(new RecipeSwitch()));

    private PetCollars() {
    }

    public static void initialize() {
        ResourceConditions.register(RECIPE_CONDITION);
        UseEntityCallback.EVENT.register(PetCollars::useOnEntity);
        UseBlockCallback.EVENT.register(PetCollars::useOnBlock);
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> protectDroppedCollar(entity));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> welcomeBack(handler.player));
        ServerTickEvents.END_SERVER_TICK.register(PetCollars::showHints);
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> CollarCommands.register(dispatcher));
    }

    /** The collar recipe exists only while the feature is on; switching it reloads the data packs. */
    private record RecipeSwitch() implements ResourceCondition {
        @Override
        public ResourceConditionType<?> getType() {
            return RECIPE_CONDITION;
        }

        @Override
        public boolean test(HolderGetter.@Nullable Provider registries) {
            FeatureSwitches.readByData("setting:petCollars", config -> config.petCollars);
            return ServerConfig.get().petCollars;
        }
    }

    // ---- putting a collar on and taking it off ---------------------------------------------------

    private static InteractionResult useOnEntity(Player player, Level level, InteractionHand hand, Entity entity, @Nullable EntityHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer) || player.isSpectator() || !ServerConfig.get().petCollars) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.SHEARS) && player.isSecondaryUseActive() && entity.entityTags().contains(COLLAR_TAG)
                && TamedPets.ownedBy(entity, player.getUUID())) {
            takeOff(serverPlayer, hand, held, entity);
            return InteractionResult.SUCCESS;
        }
        if (!CollarItems.isCollar(held)) {
            return InteractionResult.PASS;
        }
        if (CollarItems.reference(held) != null) {
            tell(serverPlayer, message("use_on_anchor", "Use this collar on a charged respawn anchor in the Nether."));
            return InteractionResult.FAIL;
        }
        if (!TamedPets.isPet(entity)) {
            // A collar is a name tag underneath; one renamed in an anvil must never name a mob and be used up.
            if (held.has(DataComponents.CUSTOM_NAME)) {
                tell(serverPlayer, message("not_a_pet", "Collars only fit tamed animals."));
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        }
        if (!TamedPets.ownedBy(entity, player.getUUID())) {
            tell(serverPlayer, message("not_yours", "Only its owner can put a collar on %s.", entity.getName()));
            return InteractionResult.FAIL;
        }
        if (entity.entityTags().contains(COLLAR_TAG)) {
            tell(serverPlayer, message("already", "%s already wears a collar.", entity.getName()));
            return InteractionResult.FAIL;
        }
        entity.addTag(COLLAR_TAG);
        held.consume(1, player);
        level.playSound(null, entity, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.NEUTRAL, 1, 1);
        if (ServerConfig.get().everyPetLeavesCollar) {
            tell(serverPlayer, message("put_on_every_pet", "%s now wears a collar, so it leaves one when it dies even if this server stops giving every pet a collar.",
                    entity.getName()));
        } else {
            tell(serverPlayer, message("put_on", "%s now wears a collar. If it dies, use the collar it leaves on a charged respawn anchor in the Nether.",
                    entity.getName()));
        }
        return InteractionResult.SUCCESS;
    }

    private static void takeOff(ServerPlayer player, InteractionHand hand, ItemStack shears, Entity pet) {
        pet.removeTag(COLLAR_TAG);
        shears.hurtAndBreak(1, player, hand);
        player.getInventory().placeItemBackInInventory(CollarItems.blank(), Prediction.SERVER_ONLY);
        pet.level().playSound(null, pet, SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1, 1);
        tell(player, message("taken_off", "You took %s's collar off.", pet.getName()));
    }

    // ---- dying ---------------------------------------------------------------------------------

    /**
     * Called as a living entity dies, before anything drops. A pet that leaves a collar (every tamed pet with an owner,
     * or with "every tamed pet leaves a collar" off only one wearing a collar) is saved with everything it carries and
     * leaves its collar; the return value tells the caller to drop nothing else. With the feature off, a collared pet
     * dies as in vanilla and its collar drops as a blank one, so the collar is never lost.
     */
    public static boolean saveDyingPet(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return false;
        }
        boolean wearsCollar = entity.entityTags().contains(COLLAR_TAG);
        if (!wearsCollar && !TamedPets.canBePet(entity)) {
            return false;
        }
        CollarOnDeath outcome = CollarOnDeath.decide(ServerConfig.get(), wearsCollar, TamedPets.isPet(entity));
        CompoundTag snapshot = outcome == CollarOnDeath.SAVED ? snapshot(entity) : null;
        if (snapshot == null) {
            if (outcome == CollarOnDeath.SAVED) {
                LOGGER.error("Couldn't save the pet {} as it died; it dies as usual, and a collar it wore drops as a blank one.", entity);
            }
            // A crafted collar it wore is never lost, whatever happens to the pet.
            if (wearsCollar) {
                entity.removeTag(COLLAR_TAG);
                entity.spawnAtLocation(level, CollarItems.blank());
            }
            return false;
        }

        UUID owner = TamedPets.owner(entity);
        MinecraftServer server = level.getServer();
        FallenPets fallenPets = FallenPets.get(server);
        ServerPlayer ownerOnline = server.getPlayerList().getPlayer(owner);
        BlockPos pos = entity.blockPosition();
        boolean safeSpot = hasGroundBelow(level, pos);
        FallenPet fallen = fallenPets.recordDeath(new FallenPet(0, 0, owner, entity.getUUID(),
                BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), entity.getName().getString(),
                level.dimension().identifier(), pos, level.getGameTime(), SharedConstants.getCurrentVersion().dataVersion().version(),
                snapshot, ownerOnline != null, safeSpot || ownerOnline != null));

        ItemStack collar = CollarItems.forFallen(fallen, level.registryAccess());
        if (safeSpot) {
            ItemEntity dropped = entity.spawnAtLocation(level, collar);
            if (dropped != null) {
                protect(dropped);
            }
            if (ownerOnline != null) {
                tell(ownerOnline, message("fell", "%s fell at %s in %s. Its collar lies there: use it on a charged respawn anchor in the Nether to bring it back.",
                        entity.getName(), coordinates(pos), dimensionName(fallen.dimension())));
            }
        } else if (ownerOnline != null) {
            // Over the void a dropped collar would be lost, so it goes straight to the owner.
            ownerOnline.getInventory().placeItemBackInInventory(collar, Prediction.SERVER_ONLY);
            tell(ownerOnline, message("fell_into_void", "%s fell where nothing could catch its collar, so the collar is in your inventory. Use it on a charged respawn anchor in the Nether.",
                    entity.getName()));
        }
        return true;
    }

    /** The pet as the game saves it, without its lead (that drops as usual) and without riders. */
    private static @Nullable CompoundTag snapshot(LivingEntity entity) {
        if (!entity.getType().canSerialize()) {
            return null;
        }
        String id = EntityType.getKey(entity.getType()).toString();
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(entity.problemPath(), LOGGER)) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, entity.registryAccess());
            entity.saveWithoutId(output);
            CompoundTag tag = output.buildResult();
            tag.putString("id", id);
            tag.remove("leash");
            tag.remove("Passengers");
            return tag;
        } catch (RuntimeException failure) {
            LOGGER.error("Saving a dying pet failed", failure);
            return null;
        }
    }

    /** Whether anything below the spot would stop a dropped item falling out of the world. */
    private static boolean hasGroundBelow(ServerLevel level, BlockPos pos) {
        if (pos.getY() < level.getMinY()) {
            return false;
        }
        BlockPos.MutableBlockPos below = pos.mutable();
        while (below.getY() >= level.getMinY()) {
            BlockState state = level.getBlockState(below);
            if (!state.getCollisionShape(level, below).isEmpty() || !state.getFluidState().isEmpty()) {
                return true;
            }
            below.move(0, -1, 0);
        }
        return false;
    }

    /** A dropped collar holding a pet never despawns and can't be destroyed; it floats on lava by its own data. */
    private static void protectDroppedCollar(Entity entity) {
        if (entity instanceof ItemEntity item && ServerConfig.get().petCollars && CollarItems.reference(item.getItem()) != null) {
            protect(item);
        }
    }

    private static void protect(ItemEntity item) {
        item.setUnlimitedLifetime();
        item.setPermanentlyInvulnerable(true);
    }

    /** Tells a returning owner about pets that fell while they were away, and hands over collars that waited. */
    private static void welcomeBack(ServerPlayer player) {
        if (!ServerConfig.get().petCollars) {
            return;
        }
        FallenPets fallenPets = FallenPets.get(player.level().getServer());
        for (FallenPet fallen : fallenPets.ownedBy(player.getUUID())) {
            FallenPet updated = fallen;
            if (!fallen.notified()) {
                tell(player, message("fell_while_away", "While you were away, %s fell at %s in %s. Use its collar on a charged respawn anchor in the Nether to bring it back.",
                        fallen.name(), coordinates(fallen.pos()), dimensionName(fallen.dimension())));
                updated = updated.told();
            }
            if (!fallen.delivered()) {
                player.getInventory().placeItemBackInInventory(CollarItems.forFallen(fallen, player.registryAccess()), Prediction.SERVER_ONLY);
                tell(player, message("collar_delivered", "%s's collar is in your inventory.", fallen.name()));
                updated = updated.handedOver();
            }
            if (updated != fallen) {
                fallenPets.put(updated);
            }
        }
    }

    // ---- bringing a pet back -------------------------------------------------------------------

    private static InteractionResult useOnBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel) || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        CollarItems.Reference reference = CollarItems.reference(held);
        BlockPos pos = hit.getBlockPos();
        BlockState anchor = level.getBlockState(pos);
        if (reference == null || !anchor.is(Blocks.RESPAWN_ANCHOR) || !ServerConfig.get().petCollars) {
            return InteractionResult.PASS;
        }
        FallenPets fallenPets = FallenPets.get(serverLevel.getServer());
        FallenPet fallen = fallenPets.get(reference.record());
        if (fallen == null || !fallen.pet().equals(reference.pet())) {
            tell(serverPlayer, message("already_back", "This collar's pet has already come back."));
            return InteractionResult.FAIL;
        }
        if (fallen.copy() != reference.copy()) {
            tell(serverPlayer, message("replaced", "This collar was replaced by a newer one, so it no longer works."));
            return InteractionResult.FAIL;
        }
        // Outside the Nether a charged anchor explodes when used; the collar refuses first, so nobody is blown up.
        if (!RespawnAnchorBlock.canSetSpawn(serverLevel, pos)) {
            tell(serverPlayer, message("nether_only", "Respawn anchors only work in the Nether, so the collar can't bring %s back here.", fallen.name()));
            return InteractionResult.FAIL;
        }
        int charge = anchor.getValue(RespawnAnchorBlock.CHARGE);
        if (charge <= 0) {
            tell(serverPlayer, message("no_charge", "Charge the respawn anchor with glowstone first."));
            return InteractionResult.FAIL;
        }

        Entity pet = restore(fallen, serverLevel);
        if (pet == null) {
            tell(serverPlayer, message("unreadable", "The server couldn't bring %s back. It stays in the collar; the server log has the details.", fallen.name()));
            return InteractionResult.FAIL;
        }
        Optional<Vec3> spot = RespawnAnchorBlock.findStandUpPosition(pet.getType(), serverLevel, pos);
        if (spot.isEmpty()) {
            tell(serverPlayer, message("no_room", "There's no room beside the respawn anchor for %s.", fallen.name()));
            return InteractionResult.FAIL;
        }
        pet.snapTo(spot.get().x, spot.get().y, spot.get().z, pet.getYRot(), 0);
        // The record goes first: whatever happens next, this pet can only come back once.
        if (!fallenPets.remove(fallen)) {
            return InteractionResult.FAIL;
        }
        if (!serverLevel.addFreshEntity(pet)) {
            fallenPets.put(fallen);
            tell(serverPlayer, message("unreadable", "The server couldn't bring %s back. It stays in the collar; the server log has the details.", fallen.name()));
            return InteractionResult.FAIL;
        }
        serverLevel.setBlock(pos, anchor.setValue(RespawnAnchorBlock.CHARGE, charge - 1), 3);
        serverLevel.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1, 1);
        serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, pet.getX(), pet.getY() + pet.getBbHeight() / 2, pet.getZ(),
                40, pet.getBbWidth() / 2, pet.getBbHeight() / 2, pet.getBbWidth() / 2, 0.05);
        held.shrink(1);
        tell(serverPlayer, message("back", "%s is back!", pet.getName()));
        ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(fallen.owner());
        if (owner != null && owner != serverPlayer) {
            tell(owner, message("back_by", "%s brought %s back at a respawn anchor.", serverPlayer.getName(), pet.getName()));
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * The pet from its record, upgraded to this game version, not yet in the level, healed and calm: full health,
     * no effects, no fire, no fall. It keeps its UUID, so horns bound to it still call it, unless something else has
     * taken that UUID meanwhile.
     */
    private static @Nullable Entity restore(FallenPet fallen, ServerLevel level) {
        MinecraftServer server = level.getServer();
        CompoundTag tag = fallen.entity().copy();
        int currentVersion = SharedConstants.getCurrentVersion().dataVersion().version();
        try {
            if (fallen.dataVersion() < currentVersion) {
                tag = (CompoundTag) server.getFixerUpper().update(References.ENTITY, new Dynamic<>(NbtOps.INSTANCE, tag),
                        fallen.dataVersion(), currentVersion).getValue();
            }
            if (server.overworld().getEntityInAnyDimension(fallen.pet()) != null) {
                tag.remove("UUID");
            }
            Entity entity = EntityType.loadEntityRecursive(tag, level, new EntitySpawnRequest(EntitySpawnReason.LOAD, true), loaded -> loaded);
            if (entity instanceof LivingEntity living) {
                living.removeAllEffects();
                living.setHealth(living.getMaxHealth());
                living.clearFire();
                living.resetFallDistance();
                living.setAirSupply(living.getMaxAirSupply());
                living.setTicksFrozen(0);
                living.setDeltaMovement(Vec3.ZERO);
                return living;
            }
            LOGGER.error("Pet record {} for {} didn't load as a living entity", fallen.id(), fallen.name());
        } catch (RuntimeException failure) {
            LOGGER.error("Pet record {} for {} couldn't be loaded", fallen.id(), fallen.name(), failure);
        }
        return null;
    }

    // ---- hints for players without the mod -----------------------------------------------------

    /** A player holding a blank collar sees whether the pet they look at already wears one. */
    private static void showHints(MinecraftServer server) {
        if (server.getTickCount() % HINT_INTERVAL_TICKS != 0 || !ServerConfig.get().petCollars) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator() || !(CollarItems.isBlank(player.getMainHandItem()) || CollarItems.isBlank(player.getOffhandItem()))) {
                continue;
            }
            Entity pet = lookedAtPet(player);
            if (pet == null) {
                continue;
            }
            Component hint;
            if (pet.entityTags().contains(COLLAR_TAG)) {
                hint = message("hint_wears", "%s wears a collar", pet.getName());
            } else if (TamedPets.ownedBy(pet, player.getUUID())) {
                hint = message("hint_put_on", "Use the collar to put it on %s", pet.getName());
            } else {
                hint = message("hint_not_yours", "%s belongs to someone else", pet.getName());
            }
            player.sendOverlayMessage(hint);
        }
    }

    private static @Nullable Entity lookedAtPet(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(HINT_REACH));
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1), TamedPets::isPet, HINT_REACH * HINT_REACH);
        return hit == null ? null : hit.getEntity();
    }

    // ---- text ----------------------------------------------------------------------------------

    static MutableComponent message(String key, String fallback, Object... arguments) {
        return Component.translatableWithFallback("vanilla_plus_features.collar." + key, fallback, arguments);
    }

    private static void tell(ServerPlayer player, Component message) {
        player.sendSystemMessage(message.copy().withStyle(ChatFormatting.GRAY));
    }

    static MutableComponent coordinates(BlockPos pos) {
        return Component.literal(pos.getX() + " " + pos.getY() + " " + pos.getZ()).withStyle(ChatFormatting.GREEN);
    }

    static Component dimensionName(Identifier dimension) {
        return switch (dimension.toString()) {
            case "minecraft:overworld" -> Component.translatableWithFallback("vanilla_plus_features.grave.overworld", "the Overworld");
            case "minecraft:the_nether" -> Component.translatableWithFallback("vanilla_plus_features.grave.the_nether", "the Nether");
            case "minecraft:the_end" -> Component.translatableWithFallback("vanilla_plus_features.grave.the_end", "the End");
            default -> Component.literal(dimension.toString());
        };
    }
}
