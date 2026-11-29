package com.horrormod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ToolMaterial;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

public class HorrorMod implements ModInitializer {
    public static final String MOD_ID = "horrormod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final int JUMP_COOLDOWN_TICKS = 15 * 20;
    public static final String[] ABILITIES = {"speed", "hulk", "flyer"};

    public static EntityType<StatueEntity> STATUE;
    public static EntityType<MonsterEntity> MONSTER;

    public static Item STATUE_ITEM, PISTOL, SMG, AK, KNIFE, BAT, KATANA;
    public static Item GINGERBREAD, PIE, CANDY, MEDKIT, MUSIC_BOX;

    private static final Map<UUID, Integer> COOLDOWN = new HashMap<>();
    private static final Map<UUID, Integer> MENU_AT = new HashMap<>();

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    private static Item reg(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id(name));
        return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
    }

    private static Item.Settings food(int nutrition, float sat) {
        return new Item.Settings().food(new FoodComponent.Builder().nutrition(nutrition).saturationModifier(sat).build());
    }

    @Override
    public void onInitialize() {
        Dialogue.load();

        RegistryKey<EntityType<?>> sk = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("statue"));
        STATUE = Registry.register(Registries.ENTITY_TYPE, sk,
                EntityType.Builder.create(StatueEntity::new, SpawnGroup.MISC)
                        .dimensions(0.6f, 1.5f).maxTrackingRange(10).build(sk));

        RegistryKey<EntityType<?>> mk = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("monster"));
        MONSTER = Registry.register(Registries.ENTITY_TYPE, mk,
                EntityType.Builder.create(MonsterEntity::new, SpawnGroup.MONSTER)
                        .dimensions(3.2f, 2.8f).maxTrackingRange(16).makeFireImmune().build(mk));

        FabricDefaultAttributeRegistry.register(STATUE, StatueEntity.createStatueAttributes());
        FabricDefaultAttributeRegistry.register(MONSTER, MonsterEntity.createMonsterAttributes());

        STATUE_ITEM = reg("statue", StatueItem::new, new Item.Settings().maxCount(1));
        PISTOL = reg("pistol", s -> new GunItem(s, GunItem.Kind.PISTOL), new Item.Settings().maxCount(1));
        SMG = reg("smg", s -> new GunItem(s, GunItem.Kind.SMG), new Item.Settings().maxCount(1));
        AK = reg("ak", s -> new GunItem(s, GunItem.Kind.AK), new Item.Settings().maxCount(1));
        KNIFE = reg("knife", Item::new, ToolMaterial.IRON.applySwordSettings(new Item.Settings(), 1.0f, -1.2f));
        BAT = reg("bat", Item::new, ToolMaterial.WOOD.applySwordSettings(new Item.Settings(), 4.0f, -2.8f));
        KATANA = reg("katana", Item::new, ToolMaterial.DIAMOND.applySwordSettings(new Item.Settings(), 4.0f, -2.0f));
        GINGERBREAD = reg("gingerbread", Item::new, food(4, 0.4f));
        PIE = reg("pie", Item::new, food(7, 0.6f));
        CANDY = reg("candy", Item::new, food(2, 0.2f));
        MEDKIT = reg("medkit", MedkitItem::new, new Item.Settings().maxCount(8));
        MUSIC_BOX = reg("music_box", MusicBoxItem::new, new Item.Settings().maxCount(1));

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(e -> e.add(STATUE_ITEM));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(e -> {
            e.add(PISTOL);
            e.add(SMG);
            e.add(AK);
            e.add(KNIFE);
            e.add(BAT);
            e.add(KATANA);
            e.add(MEDKIT);
            e.add(MUSIC_BOX);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(e -> {
            e.add(GINGERBREAD);
            e.add(PIE);
            e.add(CANDY);
        });

        PayloadTypeRegistry.playC2S().register(DoubleJumpPayload.ID, DoubleJumpPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ChoicePayload.ID, ChoicePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ScreenPayload.ID, ScreenPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ChoicePayload.ID,
                (payload, ctx) -> Dialogue.handleChoice(ctx.player(), payload.kind(), payload.index()));

        ServerPlayNetworking.registerGlobalReceiver(DoubleJumpPayload.ID, (payload, ctx) -> {
            ServerPlayerEntity p = ctx.player();
            if (!"flyer".equals(getAbility(p)) || p.isOnGround()) return;
            int now = ctx.server().getTicks();
            Integer last = COOLDOWN.get(p.getUuid());
            if (last != null && now - last < JUMP_COOLDOWN_TICKS) {
                int left = (JUMP_COOLDOWN_TICKS - (now - last) + 19) / 20;
                p.sendMessage(Text.literal("Перезарядка: " + left + " сек").formatted(Formatting.RED), true);
                return;
            }
            COOLDOWN.put(p.getUuid(), now);
            Vec3d v = p.getVelocity();
            p.setVelocity(v.x, 0.7, v.z);
            p.fallDistance = 0;
            p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p));
            ServerWorld sw = (ServerWorld) p.getWorld();
            sw.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 12, 0.3, 0.1, 0.3, 0.02);
            sw.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_BREEZE_JUMP,
                    SoundCategory.PLAYERS, 0.8f, 1.2f);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity p = handler.player;
            if (!p.getCommandTags().contains("horror_got_statue")) {
                p.addCommandTag("horror_got_statue");
                p.giveItemStack(new ItemStack(STATUE_ITEM));
                p.sendMessage(Text.literal("В твоём инвентаре появилась странная статуэтка...")
                        .formatted(Formatting.DARK_GRAY, Formatting.ITALIC), false);
            }
            if (getAbility(p) == null) {
                MENU_AT.put(p.getUuid(), server.getTicks() + 60); // меню выбора способности откроется через 3 сек
            } else {
                applyAbility(p);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> applyAbility(newP));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int t = server.getTicks();
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                Integer last = COOLDOWN.get(p.getUuid());
                if (last != null && t - last == JUMP_COOLDOWN_TICKS) {
                    p.sendMessage(Text.literal("Двойной прыжок готов!").formatted(Formatting.GREEN), true);
                }
                Integer at = MENU_AT.get(p.getUuid());
                if (at != null && t >= at) {
                    MENU_AT.remove(p.getUuid());
                    if (getAbility(p) == null) Dialogue.openAbilityMenu(p);
                }
                if (t % 40 == 0) applyAbility(p);
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            // /horrorability без аргументов открывает меню выбора способности
            dispatcher.register(CommandManager.literal("horrorability").executes(c -> {
                ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                if (getAbility(p) != null) {
                    p.sendMessage(Text.literal("Способность уже выбрана.").formatted(Formatting.RED), false);
                    return 0;
                }
                Dialogue.openAbilityMenu(p);
                return 1;
            }));
        });
    }

    // ---------- вспомогательное ----------
    public static String getAbility(PlayerEntity p) {
        for (String a : ABILITIES) {
            if (p.getCommandTags().contains("horror_" + a)) return a;
        }
        return null;
    }

    public static void applyAbility(ServerPlayerEntity p) {
        String a = getAbility(p);
        if (a == null) return;
        if (a.equals("speed") && !p.hasStatusEffect(StatusEffects.SPEED)) {
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, StatusEffectInstance.INFINITE, 0, false, false, true));
        }
        if (a.equals("hulk") && !p.hasStatusEffect(StatusEffects.STRENGTH)) {
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, StatusEffectInstance.INFINITE, 1, false, false, true));
        }
    }

    // Предмет попадает в руку, если она пуста, иначе в инвентарь.
    public static void giveInHand(ServerPlayerEntity p, ItemStack s) {
        if (p.getMainHandStack().isEmpty()) p.setStackInHand(Hand.MAIN_HAND, s);
        else p.giveItemStack(s);
    }

    // Телепорт сущности на 4-8 блоков от игрока, на свободное место.
    public static void teleportNear(ServerWorld sw, Entity e, PlayerEntity o) {
        for (int i = 0; i < 16; i++) {
            double a = Math.random() * Math.PI * 2;
            double r = 4 + Math.random() * 4;
            double x = o.getX() + Math.cos(a) * r;
            double z = o.getZ() + Math.sin(a) * r;
            BlockPos bp = BlockPos.ofFloored(x, o.getY(), z);
            if (sw.getBlockState(bp).isAir() && sw.getBlockState(bp.up()).isAir() && !sw.getBlockState(bp.down()).isAir()) {
                e.requestTeleport(x, bp.getY(), z);
                return;
            }
        }
        e.requestTeleport(o.getX() + 2, o.getY(), o.getZ());
    }
}
