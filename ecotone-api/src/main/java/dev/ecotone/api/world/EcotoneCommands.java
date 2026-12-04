package dev.ecotone.api.world;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.decision.ActionDefinition;
import dev.ecotone.api.decision.UtilityReasoner;
import dev.ecotone.api.need.NeedType;
import dev.ecotone.api.personality.Trait;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import com.mojang.brigadier.arguments.FloatArgumentType;
import dev.ecotone.api.EcotoneRegistries;
import dev.ecotone.api.core.EcoId;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Comandos de depuracion: {@code /ecotone inspect <entidad>} muestra que piensa una criatura.
 */
public final class EcotoneCommands {
    private EcotoneCommands() {}

    static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("ecotone")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("inspect")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> inspect(ctx.getSource(), EntityArgument.getEntity(ctx, "target")))))
                .then(Commands.literal("setneed")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("need", IdentifierArgument.id())
                                        .then(Commands.argument("value", FloatArgumentType.floatArg(0f, 1f))
                                                .executes(ctx -> setNeed(ctx.getSource(),
                                                        EntityArgument.getEntities(ctx, "targets"),
                                                        IdentifierArgument.getId(ctx, "need"),
                                                        FloatArgumentType.getFloat(ctx, "value")))))))
                .then(Commands.literal("paths")
                        .executes(ctx -> {
                            String text = dev.ecotone.api.world.path.PathStats.summary();
                            ctx.getSource().sendSuccess(() -> Component.literal(text), false);
                            return 1;
                        })
                        .then(Commands.literal("reset").executes(ctx -> {
                            dev.ecotone.api.world.path.PathStats.reset();
                            ctx.getSource().sendSuccess(() -> Component.literal("Contadores de rutas a cero"), false);
                            return 1;
                        }))));
    }

    /** {@code /ecotone setneed <entidades> <necesidad> <0-1>}: fija una necesidad, para probar. */
    private static int setNeed(CommandSourceStack source, Collection<? extends Entity> targets, Identifier needId, float value) {
        EcoId id = EcoId.of(needId.getNamespace(), needId.getPath());
        NeedType need = EcotoneRegistries.NEEDS.get(id).orElse(null);
        if (need == null) {
            source.sendFailure(Component.literal("No existe la necesidad " + id));
            return 0;
        }
        int changed = 0;
        for (Entity e : targets) {
            EcoBrain brain = EcotoneWorld.brainOf(e).orElse(null);
            if (brain == null) continue;
            brain.needs().set(need, value);
            e.getData(EcotoneAttachments.CREATURE).markUrgent();
            changed++;
        }
        int n = changed;
        source.sendSuccess(() -> Component.literal(id + " = " + value + " en " + n + " criaturas"), true);
        return n;
    }

    private static int inspect(CommandSourceStack source, Entity entity) throws CommandSyntaxException {
        if (!(entity instanceof Mob mob) || !mob.hasData(EcotoneAttachments.CREATURE)
                || mob.getData(EcotoneAttachments.CREATURE).brain() == null) {
            source.sendFailure(Component.literal("Esa entidad no esta controlada por Ecotone."));
            return 0;
        }
        EcoBrain brain = mob.getData(EcotoneAttachments.CREATURE).brain();
        long now = mob.level().getGameTime();
        StringBuilder sb = new StringBuilder();
        sb.append("== ").append(brain.species().id()).append(" #").append(mob.getId()).append(" ==\n");
        UtilityReasoner.Decision d = brain.currentDecision();
        sb.append("Accion: ").append(d == null ? "ninguna" : d.id() + String.format(Locale.ROOT, " (%.2f)", d.score()))
                .append(", desde hace ").append(brain.ticksInCurrentAction(now) / 20).append(" s\n");

        sb.append("Necesidades:");
        for (NeedType n : brain.needs().registry().entries()) {
            sb.append(String.format(Locale.ROOT, " %s=%.2f", n.id().path(), brain.needs().get(n)));
        }
        sb.append("\nPersonalidad:");
        for (Trait t : Trait.all()) {
            sb.append(String.format(Locale.ROOT, " %s=%.2f", t.name().toLowerCase(Locale.ROOT), brain.personality().get(t)));
        }
        sb.append("\nPuntuaciones:");
        List<ActionDefinition> actions = brain.species().actions();
        float[] scores = UtilityReasoner.INSTANCE.scoreAll(actions,
                new WorldDecisionContext(brain, mob, now, CreatureTicker.dayTime(mob.level())));
        for (int i = 0; i < scores.length; i++) {
            sb.append(String.format(Locale.ROOT, " %s=%.2f", actions.get(i).id().path(), scores[i]));
        }
        sb.append("\nRecuerda:");
        int[] count = {0};
        brain.memory().forEach(now, m -> {
            count[0]++;
            sb.append(String.format(Locale.ROOT, "\n  %s #%d por %s (%.2f)", m.kind().path(), m.sourceKey(),
                    m.sense().name().toLowerCase(Locale.ROOT), m.confidence()));
        });
        if (count[0] == 0) sb.append(" nada");
        var route = dev.ecotone.api.world.path.Navigator.routeOf(mob);
        if (!route.isEmpty()) {
            sb.append("\nRuta:");
            for (var p : route) sb.append(String.format(Locale.ROOT, " (%.1f %.0f %.1f%s)", p.x(), p.y(), p.z(), p.fixed() ? "!" : ""));
        }
        String text = sb.toString();
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
