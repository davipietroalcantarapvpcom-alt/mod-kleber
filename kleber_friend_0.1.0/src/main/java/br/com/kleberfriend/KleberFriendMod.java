package br.com.kleberfriend;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class KleberFriendMod implements ModInitializer {

    public static final String MOD_ID = "kleberfriend";

    private static final Map<UUID, State> STATES = new HashMap<>();

    private enum Stage {
        INTRO,
        WOOD,
        FRIEND_QUESTION,
        FRIEND,
        GOOD_END,
        BAD_END
    }

    private static class State {
        Stage stage = Stage.INTRO;
        int timer = 0;
        UUID kleberUuid;
    }

    @Override
    public void onInitialize() {

        ServerPlayConnectionEvents.JOIN.register((handler, packetSender, server) -> {

            ServerPlayerEntity player = handler.player;

            State state = STATES.computeIfAbsent(
                player.getUuid(),
                k -> new State()
            );

            if (state.stage == Stage.INTRO) {

                player.sendMessage(
                    Text.literal("Kleber: ...oi. Eu estava esperando por você.")
                        .formatted(Formatting.GRAY)
                );

                player.sendMessage(
                    Text.literal("Kleber: Pegue 32 madeiras para mim. Quero construir uma casa.")
                        .formatted(Formatting.YELLOW)
                );

                state.stage = Stage.WOOD;
            }
        });

        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {

            State state = STATES.get(sender.getUuid());

            if (state == null) return true;

            String raw = message.getContent()
                .getString()
                .trim()
                .toLowerCase();

            if (state.stage == Stage.FRIEND_QUESTION) {

                if (raw.equals("sim")) {

                    becomeFriend(sender, state);

                } else if (raw.equals("não") || raw.equals("nao")) {

                    badChoice(sender, state);

                } else {

                    sender.sendMessage(
                        Text.literal("Kleber: responda com apenas sim ou não.")
                            .formatted(Formatting.RED)
                    );
                }

                return false;
            }

            return true;
        });

        ServerTickEvents.END_SERVER_TICK.register(KleberFriendMod::tick);
    }

    private static void tick(MinecraftServer server) {

        if (server.getTicks() % 20 != 0) return;

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {

            State state = STATES.computeIfAbsent(
                player.getUuid(),
                k -> new State()
            );

            if (state.stage == Stage.WOOD) {

                if (countWood(player) >= 32) {

                    player.sendMessage(
                        Text.literal("Kleber: obrigado... agora olha para trás.")
                            .formatted(Formatting.DARK_GRAY)
                    );

                    spawnKleber(player, state);

                    player.sendMessage(
                        Text.literal("Kleber: Você fez isso bem. Só faltam algumas coisas...")
                            .formatted(Formatting.GRAY)
                    );

                    state.stage = Stage.FRIEND_QUESTION;

                    player.sendMessage(
                        Text.literal("Kleber: você quer ser meu amigo?")
                            .formatted(Formatting.DARK_RED)
                    );
                }

            } else if (state.stage == Stage.FRIEND) {

                if (countWool(player) >= 3 && state.timer > 0) {

                    state.stage = Stage.GOOD_END;

                    player.sendMessage(
                        Text.literal("Kleber: você conseguiu.")
                            .formatted(Formatting.GREEN)
                    );

                    player.sendMessage(
                        Text.literal("FINAL 1 — VOCÊ CONFIOU EM KLEBER")
                            .formatted(Formatting.GOLD)
                    );

                } else if (state.timer > 0) {

                    state.timer--;

                    if (state.timer == 0) {
                        badChallenge(player, state);
                    }
                }
            }
        }
    }

    private static int countWood(PlayerEntity player) {

        int count = 0;

        for (var stack : player.getInventory().getMainStacks()) {

            String item = stack.getItem().getTranslationKey();

            if (item.contains("log")
                || item.contains("wood")
                || item.contains("planks")) {

                count += stack.getCount();
            }
        }

        return count;
    }

    private static int countWool(PlayerEntity player) {

        int count = 0;

        for (var stack : player.getInventory().getMainStacks()) {

            if (stack.getItem().getTranslationKey().contains("wool")) {
                count += stack.getCount();
            }
        }

        return count;
    }

    private static void spawnKleber(
        ServerPlayerEntity player,
        State state
    ) {

        ZombieEntity zombie = EntityType.ZOMBIE.create(
            player.getEntityWorld(),
            net.minecraft.entity.SpawnReason.TRIGGERED
        );

        if (zombie == null) return;

        BlockPos pos = player.getBlockPos().add(2, 0, 2);

        zombie.refreshPositionAndAngles(
            pos,
            player.getYaw(),
            0
        );

        zombie.setCustomName(Text.literal("Kleber"));
        zombie.setCustomNameVisible(true);
        zombie.setPersistent();
        zombie.setAiDisabled(true);
        zombie.setSilent(true);
        zombie.addCommandTag("kleber_friend");

        player.getEntityWorld().spawnEntity(zombie);

        state.kleberUuid = zombie.getUuid();
    }

    private static void becomeFriend(
        ServerPlayerEntity player,
        State state
    ) {

        state.stage = Stage.FRIEND;

        player.sendMessage(
            Text.literal("Kleber: então somos amigos agora.")
                .formatted(Formatting.GREEN)
        );

        player.sendMessage(
            Text.literal("CONQUISTA: Você virou amigo de Kleber")
                .formatted(Formatting.GOLD)
        );

        player.sendMessage(
            Text.literal("Kleber: tenho um desafio para você. Pegue 3 lãs em 45 segundos.")
                .formatted(Formatting.YELLOW)
        );

        state.timer = 45;
    }

    private static void badChoice(
        ServerPlayerEntity player,
        State state
    ) {

        state.stage = Stage.BAD_END;

        player.sendMessage(
            Text.literal("Kleber: ...não.")
                .formatted(Formatting.DARK_RED)
        );

        player.sendMessage(
            Text.literal("Kleber: eu achei que éramos amigos.")
                .formatted(Formatting.DARK_RED)
        );

        player.sendMessage(
            Text.literal("FINAL 3 — VOCÊ NÃO QUIS SER AMIGO DE KLEBER")
                .formatted(Formatting.DARK_RED)
        );

        player.damage(
            player.getEntityWorld(),
            player.getDamageSources().outOfWorld(),
            1000.0F
        );
    }

    private static void badChallenge(
        ServerPlayerEntity player,
        State state
    ) {

        state.stage = Stage.BAD_END;

        player.sendMessage(
            Text.literal("Kleber: você falhou.")
                .formatted(Formatting.DARK_RED)
        );

        player.sendMessage(
            Text.literal("FINAL 2 — KLEBER NÃO PERDOOU SUA FALHA")
                .formatted(Formatting.DARK_RED)
        );

        player.damage(
            player.getEntityWorld(),
            player.getDamageSources().outOfWorld(),
            1000.0F
        );
    }
}
