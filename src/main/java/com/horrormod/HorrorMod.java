package com.horrormod;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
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
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class HorrorMod implements ModInitializer {
    public static final String MOD_ID = "horrormod";
    public static final int JUMP_COOLDOWN_TICKS = 15 * 20;

    public static EntityType<StatueEntity> STATUE;
    public static EntityType<MonsterEntity> MONSTER;
    public static Item STATUE_ITEM;

    private static final Map<UUID, Integer> COOLDOWN = new HashMap<>();

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        RegistryKey<EntityType<?>> sk = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("statue"));
        STATUE = Registry.register(Registries.ENTITY_TYPE, sk,
                EntityType.Builder.create(StatueEntity::new, SpawnGroup.MISC)
                        .dimensions(0.6f, 1.5f).maxTrackingRange(10).build(sk));

        RegistryKey<EntityType<?>> mk = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("monster"));
        MONSTER = Registry.register(Registries.ENTITY_TYPE, mk,
                EntityType.Builder.create(MonsterEntity::new, SpawnGroup.MONSTER)
                        .dimensions(1.8f, 1.5f).maxTrackingRange(16).makeFireImmune().build(mk));

        FabricDefaultAttributeRegistry.register(STATUE, StatueEntity.createStatueAttributes());
        FabricDefaultAttributeRegistry.register(MONSTER, MonsterEntity.createMonsterAttributes());

        RegistryKey<Item> ik = RegistryKey.of(RegistryKeys.ITEM, id("statue"));
        STATUE_ITEM = Registry.register(Registries.ITEM, ik,
                new StatueItem(new Item.Settings().registryKey(ik).maxCount(1)));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(e -> e.add(STATUE_ITEM));

        PayloadTypeRegistry.playC2S().register(DoubleJumpPayload.ID, DoubleJumpPayload.CODEC);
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
                p.sendMessage(Text.literal("Выбери способность (навсегда):").formatted(Formatting.GOLD), false);
                MutableText line = Text.literal("");
                line.append(abilityButton("Скорость", "speed", Formatting.AQUA)).append(" ");
                line.append(abilityButton("Халк", "hulk", Formatting.RED)).append(" ");
                line.append(abilityButton("Летун", "flyer", Formatting.GREEN));
                p.sendMessage(line, false);
                p.sendMessage(Text.literal("Скорость: Speed I | Халк: Сила II | Летун: двойной прыжок, перезарядка 15 сек")
                        .formatted(Formatting.GRAY), false);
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
                if (t % 40 == 0) applyAbility(p);
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("horrorreply")
                    .then(CommandManager.argument("i", IntegerArgumentType.integer(0, 20))
                            .executes(c -> {
                                Dialogue.reply(c.getSource().getPlayerOrThrow(), IntegerArgumentType.getInteger(c, "i"));
                                return 1;
                            })));
            dispatcher.register(CommandManager.literal("horrorask")
                    .then(CommandManager.argument("i", IntegerArgumentType.integer(0, 20))
                            .executes(c -> {
                                Dialogue.ask(c.getSource().getPlayerOrThrow(), IntegerArgumentType.getInteger(c, "i"));
                                return 1;
                            })));
            for (String a : new String[]{"speed", "hulk", "flyer"}) {
                dispatcher.register(CommandManager.literal("horrorability")
                        .then(CommandManager.literal(a).executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                            if (getAbility(p) != null) {
                                p.sendMessage(Text.literal("Способность уже выбрана.").formatted(Formatting.RED), false);
                                return 0;
                            }
                            p.addCommandTag("horror_" + a);
                            applyAbility(p);
                            p.sendMessage(Text.literal("Способность выбрана!").formatted(Formatting.GREEN), false);
                            return 1;
                        })));
            }
        });
    }

    private static Text abilityButton(String label, String id, Formatting color) {
        return Text.literal("[" + label + "]").formatted(color, Formatting.BOLD)
                .styled(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/horrorability " + id)));
    }

    public static String getAbility(PlayerEntity p) {
        for (String a : new String[]{"speed", "hulk", "flyer"}) {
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
}
