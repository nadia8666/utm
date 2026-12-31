package com.nadia.utm.networking;

import com.nadia.utm.behavior.parkour.Shatter;
import com.nadia.utm.behavior.space.Abandon;
import com.nadia.utm.client.ui.TabMenuLayer;
import com.nadia.utm.client.ui.abandon.AbandonScreen;
import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.entity.projectile.DroplessArrow;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.events.OxygenPayloadEvent;
import com.nadia.utm.event.events.SyncSealedDataEvent;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.gui.GlintMenu;
import com.nadia.utm.networking.payloads.*;
import com.nadia.utm.registry.attachment.utmAttachments;
import com.nadia.utm.registry.item.tool.utmTools;
import com.nadia.utm.registry.sound.ParkourSound;
import com.nadia.utm.registry.sound.utmSounds;
import com.nadia.utm.util.Eyes;
import com.nadia.utm.util.TickUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@ForceLoad
public class utmNetworking {
    public static PayloadRegistrar REGISTRAR;
    public static final List<Runnable> CALLBACKS = new ArrayList<>();

    public static <P extends CustomPacketPayload> void server(PacketDef<P> def, IPayloadHandler<P> consumer) {
        REGISTRAR.playToServer(def.type(), def.codec(), consumer);
    }

    public static <P extends CustomPacketPayload> void client(PacketDef<P> def, IPayloadHandler<P> consumer) {
        REGISTRAR.playToClient(def.type(), def.codec(), consumer);
    }

    public static void registerNetworkingEvents(final RegisterPayloadHandlersEvent event) {
        REGISTRAR = event.registrar("1");

        server(DropGravePayload.DEF, (payload, context) -> context.enqueueWork(() -> DropGravePayload.drop(payload, context)));
        server(GlintSyncPayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof GlintMenu menu) menu.unpack(payload);
        }));

        client(TabLayerPayload.DEF, (payload, context) -> context.enqueueWork(() -> TabMenuLayer.CACHE = payload.players()));
        client(ParkourTogglePayload.DEF, (payload, context) -> context.enqueueWork(() -> utmServerConfig.PARKOUR_ENABLED.set(payload.enabled())));

        server(RequestSealedDataPayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            Level level = context.player().level();
            ChunkAccess chunk = level.getChunk(payload.pos().x, payload.pos().z);
            if (chunk.hasData(utmAttachments.SEALED_AIR)) {
                context.reply(new SyncSealedDataPayload(payload.pos(), chunk.getData(utmAttachments.SEALED_AIR)));
            }
        }));

        client(SyncSealedDataPayload.DEF, (payload, context) -> context.enqueueWork(() -> NeoForge.EVENT_BUS.post(new SyncSealedDataEvent(payload))));

        server(MyAwesomeKarkParticlePayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            Player player = context.player();
            Vector3f pos = payload.pos();
            Vector3f dir = payload.dir();
            if (player.level() instanceof ServerLevel slevel) {
                Vec3 eye = player.getEyePosition();
                slevel.sendParticles(ParticleTypes.SWEEP_ATTACK, eye.x + dir.x, eye.y + dir.y - 0.25f, eye.z + dir.z, 0, payload.xOff(), 0.0F, payload.yOff(), 0.0F);

                ItemStack itemstack = player.getMainHandItem();
                if (!player.isCreative()) {

                    itemstack.setDamageValue(itemstack.getDamageValue() + 1);
                }
                int power = itemstack.getEnchantmentLevel(slevel.registryAccess().holderOrThrow(Enchantments.POWER));

                DroplessArrow proj = new DroplessArrow(EntityType.ARROW, slevel,itemstack);
                float pitch = (float) Math.toDegrees(Math.asin(-dir.y()));
                float yaw = (float) Math.toDegrees(Math.atan2(-dir.x(), dir.z()));

                proj.shootFromRotation(player, pitch, yaw, 0, 1.25F + 0.25f*power, 0);
                proj.setPos(player.getEyePosition().add(dir.x, dir.y, dir.z));
                slevel.addFreshEntity(proj);
                slevel.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PLAYER_ATTACK_SWEEP, Objects.requireNonNull(slevel.getRandomPlayer()).getSoundSource(), 1.0F, 1.0F);

            }
        }));
        server(Sword2AttackPayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            Player player = context.player();
            Vector3f pos = payload.pos();
            if (player.level() instanceof ServerLevel slevel) {
                ItemStack itemstack = player.getMainHandItem();
                boolean doom = !(itemstack.is(utmTools.SWORD2.get()));
                if (!player.isCreative() && !doom) {
                    itemstack.setDamageValue(itemstack.getDamageValue() + 1);
                }
                //kill people with hamers
                //#TEAMYELLOW
                slevel.playSound(null, pos.x, pos.y, pos.z, utmSounds.SR_SWORD, player.getSoundSource(), 0.335F, 1F);
                if (doom)
                    slevel.playSound(null, pos.x, pos.y, pos.z, utmSounds.SR_THUNDER, player.getSoundSource(), 0.255F, 1F);

                for (LivingEntity livingentity2 : slevel.getEntitiesOfClass(LivingEntity.class, new AABB(pos.x - 1, pos.y - 0.2, pos.z - 1, pos.x + 1, pos.y + 0.2, pos.z + 1).inflate(5))) {
                    if (livingentity2 != player && (livingentity2.position().distanceTo(new Vec3(pos.x, livingentity2.position().y, pos.z))) < 7) {
                        livingentity2.invulnerableTime = 0;
                        livingentity2.hurt(player.damageSources().playerAttack(player), 5 + (doom ? 5 : 0));
                        if (doom) {
                            player.invulnerableTime = 0;
                            player.hurt(player.damageSources().cramming(), 2);
                        }
                        Vec3 pos2 = livingentity2.position(); // why don't particles spawn?
                        slevel.sendParticles(ParticleTypes.CRIT, pos2.x, pos2.y, pos2.z, 15, 0.5, 0.5, 0.5, 0.2);
                        slevel.playSound(null, pos.x, pos.y, pos.z, utmSounds.SR_HIT, player.getSoundSource(), 0.25F, 1.0F);

                    }
                }
            }
        }));
        server(jumbo_josh.DEF, (payload, context) -> context.enqueueWork(() -> {
            Player player = context.player();
            Vector3f pos = payload.pos();
            String targetUUID = payload.targetUUID();
            if (player.level() instanceof ServerLevel slevel) {
                ItemStack itemstack = player.getMainHandItem();
                if (!player.isCreative()) {
                    itemstack.setDamageValue(itemstack.getDamageValue() + 1);
                }
                Entity target = slevel.getEntity(UUID.fromString(targetUUID));
                if (target instanceof LivingEntity entity) {
                    TickUtil.runIn(5, () -> { // this runs instantaneously
                        Vec3 pos2 = entity.position();
                        entity.invulnerableTime = 0;
                        entity.hurt(player.damageSources().playerAttack(player), 4); // is there a better way to get soundsources? // yes. just get it from the origin player or the target wtf.
                        slevel.playSound(null, pos2.x, pos2.y, pos2.z, utmSounds.SR_HIT, player.getSoundSource(), 0.25F, 1.0F);
                        slevel.sendParticles(ParticleTypes.CRIT, pos2.x, pos2.y, pos2.z, 15, 0.5, 0.5, 0.5, 0.2); //offsets wierd
                    }, slevel);
                }
            }
        }));
        server(LesserAtkCooldownPayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            Player player = context.player();
            Vector3f pos = payload.pos();
            Integer delay = payload.delay();
            String targetUUID = payload.targetUUID();
            if (player.level() instanceof ServerLevel slevel) {
                ItemStack itemstack = player.getMainHandItem();
                Entity target = slevel.getEntity(UUID.fromString(targetUUID));
                if (target instanceof LivingEntity entity) {
                    //  TickUtil.runIn(0, () -> {
                    slevel.playSound(null, entity.getX(), entity.getY(), entity.getZ(), utmSounds.SR_BOXING, player.getSoundSource(), 0.25F, 1.0F);
                    //        entity.invulnerableTime=delay; //change dis ish
                    //   }, slevel);
                }
            }
        }));
        server(DropkickPayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) payload.apply(player);
        }));
        server(AbandonConfirmPayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) Abandon.confirm(player);
        }));
        client(AbandonPromptPayload.DEF, (payload, context) -> context.enqueueWork(AbandonScreen::open));
        server(NavActionPayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) payload.apply(player);
        }));
        server(ParkourDamagePayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            if (payload.damage() > 0)
                player.hurt(player.damageSources().fall(), (float) (player.getMaxHealth() * (payload.damage() / 100)));
        }));
        server(PowerslideStatePayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) payload.apply(player);
        }));
        server(StanceHeightPayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) payload.apply(player);
        }));
        server(ParkourSoundPayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            var sound = ParkourSound.ALL.get(payload.name());
            if (sound != null && context.player() instanceof ServerPlayer player)
                player.level().playSound(player, player.getX(), player.getY(), player.getZ(), sound.event().get(),
                        SoundSource.PLAYERS, Math.clamp(payload.volume(), 0f, 1f), Math.clamp(payload.pitch(), 0.5f, 2f));
        }));
        REGISTRAR.playBidirectional(GetOxygenPayload.TYPE, GetOxygenPayload.CODEC, (payload, context) -> {
            if (context.flow() == PacketFlow.SERVERBOUND) {
                context.enqueueWork(() -> {
                    UUID uuid = UUID.fromString(payload.id());
                    Player player = context.player();
                    if (player.level() instanceof ServerLevel level && player instanceof ServerPlayer sPlayer) {
                        Entity entity = level.getEntity(uuid);
                        if (entity != null) {
                            Integer oxygen = entity.getExistingDataOrNull(utmAttachments.TEMPORARY_OXYGEN);
                            if (oxygen == null) oxygen = -1;
                            context.reply(new GetOxygenPayload(payload.id(), oxygen));
                        }
                    }
                });
            } else {
                context.enqueueWork(() -> NeoForge.EVENT_BUS.post(new OxygenPayloadEvent(payload)));
            }
        });

        server(EyeOffsetPayload.DEF, (payload, context) -> context.enqueueWork(() -> {
            if (payload.active()) Eyes.set(context.player().getUUID(), new Vec3(payload.offset()));
            else Eyes.clear(context.player().getUUID());
        }));

        REGISTRAR.playToServer(GlideStopPayload.TYPE, GlideStopPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> context.player().stopFallFlying()));

        REGISTRAR.playBidirectional(ShatterPayload.TYPE, ShatterPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.flow() == PacketFlow.CLIENTBOUND) Shatter.shatter(payload.pos());
            else if (context.player() instanceof ServerPlayer player) payload.apply(player);
        }));

        REGISTRAR.playBidirectional(LanternStatePayload.TYPE, LanternStatePayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.flow() == PacketFlow.CLIENTBOUND) payload.receive();
            else if (context.player() instanceof ServerPlayer player) payload.apply(player);
        }));

        for (Runnable c : CALLBACKS)
            c.run();
    }

    public static void addCallback(Runnable c) {
        if (REGISTRAR != null) c.run();
        else CALLBACKS.add(c);
    }

    static {
        utmEventHost.register(RegisterPayloadHandlersEvent.class, utmNetworking::registerNetworkingEvents);
    }
}
