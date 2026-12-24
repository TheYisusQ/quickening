package dev.quickening.api.world;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.decision.ActionDefinition;
import dev.quickening.api.decision.UtilityReasoner;
import dev.quickening.api.genetics.Alleles;
import dev.quickening.api.genetics.Ancestry;
import dev.quickening.api.genetics.Breed;
import dev.quickening.api.genetics.Gene;
import dev.quickening.api.genetics.Genes;
import dev.quickening.api.genetics.Lineage;
import dev.quickening.api.genetics.Sex;
import dev.quickening.api.need.NeedType;
import dev.quickening.api.personality.Trait;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import com.mojang.brigadier.arguments.FloatArgumentType;
import dev.quickening.api.QuickeningRegistries;
import dev.quickening.api.core.EcoId;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Comandos de depuracion: {@code /quickening inspect <entidad>} muestra que piensa una criatura.
 */
public final class QuickeningCommands {
    /** Comandos que cambian el estado de las criaturas: solo con {@code -Dquickening.debug.commands=true}. */
    private static final boolean DEV_COMMANDS = Boolean.getBoolean("quickening.debug.commands");

    private QuickeningCommands() {}

    static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("quickening")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("inspect")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> inspect(ctx.getSource(), EntityArgument.getEntity(ctx, "target")))))
                .then(Commands.literal("paths")
                        .executes(ctx -> {
                            String text = dev.quickening.api.world.path.PathStats.summary();
                            ctx.getSource().sendSuccess(() -> Component.literal(text), false);
                            return 1;
                        })
                        .then(Commands.literal("reset").executes(ctx -> {
                            dev.quickening.api.world.path.PathStats.reset();
                            ctx.getSource().sendSuccess(() -> Component.literal("Path counters reset"), false);
                            return 1;
                        }))));
        if (!DEV_COMMANDS) {
            return;
        }
        // Solo en desarrollo (-Dquickening.debug.commands=true): cambian el estado de las criaturas
        d.register(Commands.literal("quickening")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("setneed")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("need", IdentifierArgument.id())
                                        .then(Commands.argument("value", FloatArgumentType.floatArg(0f, 1f))
                                                .executes(ctx -> setNeed(ctx.getSource(),
                                                        EntityArgument.getEntities(ctx, "targets"),
                                                        IdentifierArgument.getId(ctx, "need"),
                                                        FloatArgumentType.getFloat(ctx, "value")))))))
                .then(Commands.literal("setgene")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("gene", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .then(Commands.argument("value", FloatArgumentType.floatArg(-Genes.WILD_LIMIT, Genes.BRED_LIMIT))
                                                .executes(ctx -> setGene(ctx.getSource(),
                                                        EntityArgument.getEntities(ctx, "targets"),
                                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "gene"),
                                                        FloatArgumentType.getFloat(ctx, "value")))))))
                .then(Commands.literal("setbreed")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("breed", IdentifierArgument.id())
                                        .suggests((ctx, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                Breeds.ids().stream().map(EcoId::toString), b))
                                        .executes(ctx -> setBreed(ctx.getSource(), EntityArgument.getEntities(ctx, "targets"),
                                                IdentifierArgument.getId(ctx, "breed"))))))
                .then(Commands.literal("setsex")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.literal("female").executes(ctx -> setSex(ctx.getSource(),
                                        EntityArgument.getEntities(ctx, "targets"), Sex.FEMALE)))
                                .then(Commands.literal("male").executes(ctx -> setSex(ctx.getSource(),
                                        EntityArgument.getEntities(ctx, "targets"), Sex.MALE)))))
                .then(Commands.literal("goto")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("pos", Vec3Argument.vec3())
                                        .executes(ctx -> goTo(ctx.getSource(), EntityArgument.getEntities(ctx, "targets"),
                                                Vec3Argument.getVec3(ctx, "pos")))))));
    }

    /** {@code /quickening goto <entidades> <x y z>}: manda ir a un punto, para probar las rutas. */
    private static int goTo(CommandSourceStack source, Collection<? extends Entity> targets, Vec3 pos) {
        int n = 0;
        for (Entity e : targets) {
            if (e instanceof Mob mob) {
                dev.quickening.api.world.behavior.Movement.moveTo(mob, pos.x, pos.y, pos.z, 1.0);
                n++;
            }
        }
        int sent = n;
        source.sendSuccess(() -> Component.literal("On the way: " + sent), false);
        return n;
    }

    /** {@code /quickening setneed <entidades> <necesidad> <0-1>}: fija una necesidad, para probar. */
    private static int setNeed(CommandSourceStack source, Collection<? extends Entity> targets, Identifier needId, float value) {
        EcoId id = EcoId.of(needId.getNamespace(), needId.getPath());
        NeedType need = QuickeningRegistries.NEEDS.get(id).orElse(null);
        if (need == null) {
            source.sendFailure(Component.literal("Unknown need: " + id));
            return 0;
        }
        int changed = 0;
        for (Entity e : targets) {
            EcoBrain brain = QuickeningWorld.brainOf(e).orElse(null);
            if (brain == null) continue;
            brain.needs().set(need, value);
            e.getData(QuickeningAttachments.CREATURE).markUrgent();
            changed++;
        }
        int n = changed;
        source.sendSuccess(() -> Component.literal(id + " = " + value + " on " + n + " creatures"), true);
        return n;
    }

    /** {@code /quickening setgene <entidades> <gen> <-1 a 3>}: fija un gen, para probar. */
    private static int setGene(CommandSourceStack source, Collection<? extends Entity> targets, String name, float value) {
        for (Gene gene : Gene.all()) {
            if (!gene.key().equals(name)) continue;
            int changed = 0;
            for (Entity e : targets) {
                Genes genes = Individuals.genesOf(e).orElse(null);
                if (genes == null) continue;
                Individuals.setGenes(e, genes.with(gene, value));
                changed++;
            }
            int n = changed;
            source.sendSuccess(() -> Component.literal(name + " = " + value + " on " + n + " creatures"), true);
            return n;
        }
        source.sendFailure(Component.literal("Unknown gene: " + name));
        return 0;
    }

    /** {@code /quickening setbreed <entidades> <raza>}: los hace de raza pura, para probar. */
    private static int setBreed(CommandSourceStack source, Collection<? extends Entity> targets, Identifier id) {
        Breed breed = Breeds.get(EcoId.of(id.getNamespace(), id.getPath())).orElse(null);
        if (breed == null) {
            source.sendFailure(Component.literal("Unknown breed: " + id));
            return 0;
        }
        int changed = 0;
        for (Entity e : targets) {
            Lineage lineage = Breeds.of(e.getType()).contains(breed) ? Individuals.lineageOf(e).orElse(null) : null;
            if (lineage == null) continue;
            Individuals.setLineage(e, lineage.withBreeds(Ancestry.of(breed.id()),
                    Alleles.random(breed.alleles(), new java.util.SplittableRandom())));
            changed++;
        }
        int n = changed;
        source.sendSuccess(() -> Component.literal(breed.id() + " on " + n + " creatures"), true);
        return n;
    }

    /** {@code /quickening setsex <entidades> female|male}, para probar. */
    private static int setSex(CommandSourceStack source, Collection<? extends Entity> targets, Sex sex) {
        int changed = 0;
        for (Entity e : targets) {
            Lineage lineage = Individuals.lineageOf(e).orElse(null);
            if (lineage == null || lineage.sex() == null) continue;
            Individuals.setLineage(e, lineage.withSex(sex));
            changed++;
        }
        int n = changed;
        source.sendSuccess(() -> Component.literal(sex.key() + " on " + n + " creatures"), true);
        return n;
    }

    private static int inspect(CommandSourceStack source, Entity entity) throws CommandSyntaxException {
        if (!(entity instanceof Mob mob) || !mob.hasData(QuickeningAttachments.CREATURE)
                || mob.getData(QuickeningAttachments.CREATURE).brain() == null) {
            source.sendFailure(Component.literal("That entity is not controlled by Quickening."));
            return 0;
        }
        EcoBrain brain = mob.getData(QuickeningAttachments.CREATURE).brain();
        long now = mob.level().getGameTime();
        StringBuilder sb = new StringBuilder();
        sb.append("== ").append(brain.species().id()).append(" #").append(mob.getId()).append(" ==\n");
        UtilityReasoner.Decision d = brain.currentDecision();
        sb.append("Action: ").append(d == null ? "none" : d.id() + String.format(Locale.ROOT, " (%.2f)", d.score()))
                .append(", for ").append(brain.ticksInCurrentAction(now) / 20).append(" s\n");

        sb.append("Needs:");
        for (NeedType n : brain.needs().registry().entries()) {
            sb.append(String.format(Locale.ROOT, " %s=%.2f", n.id().path(), brain.needs().get(n)));
        }
        sb.append("\nPersonality:");
        for (Trait t : Trait.all()) {
            sb.append(String.format(Locale.ROOT, " %s=%.2f", t.name().toLowerCase(Locale.ROOT), brain.personality().get(t)));
        }
        Individuals.lineageOf(mob).ifPresent(lineage -> {
            sb.append("\nBreed: ").append(lineage.ancestry().main().map(EcoId::toString).orElse(lineage.ancestry().isEmpty() ? "none" : "mixed"));
            lineage.ancestry().parts().forEach((id, part) -> sb.append(String.format(Locale.ROOT, " %s=%.1f%%", id, part * 100)));
            if (lineage.sex() != null) sb.append("\nSex: ").append(lineage.sex().key());
            if (!lineage.alleles().isEmpty()) {
                sb.append("\nAlleles:");
                lineage.alleles().copies().forEach((gene, two) -> sb.append(' ').append(gene).append('=').append(String.join("/", two)));
            }
        });
        Individuals.genesOf(mob).ifPresent(genes -> {
            sb.append("\nGenes (own/total):");
            Genes total = Individuals.totalGenesOf(mob).orElse(genes);
            for (Gene g : Gene.all()) {
                sb.append(String.format(Locale.ROOT, " %s=%+.2f/%+.2f (x%.2f)", g.key(), genes.get(g), total.get(g), Individuals.factor(mob, g)));
            }
        });
        List<String> off = QuickeningSpecies.get(mob.getType()).map(SpeciesBinding::vanillaOff).orElse(java.util.Map.of())
                .keySet().stream().filter(id -> !VanillaSwitches.allows(mob, id)).map(Object::toString).sorted().toList();
        if (!off.isEmpty()) sb.append("\nMinecraft off now: ").append(String.join(" ", off));
        sb.append("\nScores:");
        List<ActionDefinition> actions = brain.species().actions();
        float[] scores = UtilityReasoner.INSTANCE.scoreAll(actions,
                new WorldDecisionContext(brain, mob, now, CreatureTicker.dayTime(mob.level())));
        for (int i = 0; i < scores.length; i++) {
            sb.append(String.format(Locale.ROOT, " %s=%.2f", actions.get(i).id().path(), scores[i]));
        }
        sb.append("\nRemembers:");
        int[] count = {0};
        brain.memory().forEach(now, m -> {
            count[0]++;
            sb.append(String.format(Locale.ROOT, "\n  %s #%d via %s (%.2f)", m.kind().path(), m.sourceKey(),
                    m.sense().name().toLowerCase(Locale.ROOT), m.confidence()));
        });
        if (count[0] == 0) sb.append(" nothing");
        var route = dev.quickening.api.world.path.Navigator.routeOf(mob);
        if (!route.isEmpty()) {
            sb.append("\nRoute:");
            for (var p : route) sb.append(String.format(Locale.ROOT, " (%.1f %.0f %.1f%s)", p.x(), p.y(), p.z(), p.fixed() ? "!" : ""));
        }
        String text = sb.toString();
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
