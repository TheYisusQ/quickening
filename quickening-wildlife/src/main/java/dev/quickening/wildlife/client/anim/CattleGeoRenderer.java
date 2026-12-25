package dev.quickening.wildlife.client.anim;

import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.BoneSnapshots;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.quickening.api.genetics.Lineage;
import dev.quickening.api.genetics.Sex;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.world.Individuals;
import dev.quickening.wildlife.anim.AnimSync;
import dev.quickening.wildlife.body.LongBody;
import dev.quickening.wildlife.cattle.CowCoat;
import dev.quickening.wildlife.cattle.CowShape;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Vacas, toros, terneros y champinacas. Cada animal tiene su propia geometria y su propia textura
 * ({@link CowLooks}), que salen de su semilla, sus genes, su sexo y su edad; la cria es el mismo modelo
 * que la adulta y crece poco a poco. Los clips y el perfil son los de {@code cow}, uno por edad.
 */
abstract class CattleGeoRenderer<E extends Animal, S extends LivingEntityRenderState> extends CreatureGeoRenderer<E, S> {
    private static final EcoId BUILD = EcoId.of("quickening_wildlife", "build");
    /** Cada cuantos ticks se vuelve a mirar si ha cambiado algo de su aspecto. */
    private static final int CHECK = 20;

    /** Lo que se guarda de cada animal. */
    private static final class Mine {
        final CowTail tail = new CowTail();
        CowShape.Key key;
        CowLooks.Look look;
        int checked;
    }

    @SuppressWarnings("unchecked")
    private static final DataTicket<List<EntityRenderState.ShadowPiece>> SHADOW =
            DataTicket.create("quickening_cow_shadow", (Class<List<EntityRenderState.ShadowPiece>>) (Class<?>) List.class);

    protected CattleGeoRenderer(EntityRendererProvider.Context context, EntityRenderer<? super E, S> vanilla) {
        super(context, "cow", false, vanilla, new Model());
    }

    /** La misma vaca, crezca lo que crezca. */
    @Override
    protected final CreatureGeoRenderer<E, S> createBaby(EntityRendererProvider.Context context) {
        return null;
    }

    protected abstract CowShape.Kind kind(E entity);

    @Override
    protected void extractSpecies(E entity, S state, float partialTick) {}

    @Override
    protected AnimProfile profile(E entity, AnimSync sync, CreatureAnimState st) {
        if (!(st.species instanceof Mine)) st.species = new Mine();
        Mine mine = (Mine) st.species;
        // Sin datos del servidor todavia, una cria se da por recien nacida
        st.grow(sync.growth() >= AnimSync.GROWN && entity.isBaby() ? 0 : Math.min(sync.growth(), AnimSync.GROWN));
        if (mine.key == null || mine.key.growth() != st.growth || Math.abs(entity.tickCount - mine.checked) >= CHECK) {
            mine.checked = entity.tickCount;
            mine.key = key(entity, st.growth);
        }
        AnimProfile base = anim.profile();
        // Tras un rato sin verse, su sitio puede ser ya de otra: se pide de nuevo
        if (mine.look != null && mine.look.place.page() == null) mine.look = null;
        if (mine.look == null || !mine.look.key.equals(mine.key)) {
            CowLooks.Look made = CowLooks.get(mine.key, base.legs);
            if (made != null) mine.look = made;
        }
        if (mine.look != null) CowLooks.touch(mine.look);
        if (mine.look != null && LongBody.of(entity) != null) st.shift = mine.look.shift;
        return base.at(st.growth, mine.key.build() > 0);
    }

    private CowShape.Key key(E entity, int growth) {
        Optional<Lineage> lineage = Individuals.lineageOf(entity);
        boolean breeds = Individuals.breedsEnabled() && lineage.isPresent() && !lineage.get().alleles().isEmpty();
        long value = lineage.isPresent() ? lineage.get().seed() : entity.getUUID().getLeastSignificantBits();
        int seed = CowShape.seed(value);
        CowCoat coat = breeds ? CowCoat.of(lineage.get().alleles()) : CowCoat.random(seed);
        boolean male = Individuals.sexOf(entity).orElse(Sex.FEMALE) == Sex.MALE;
        int build = male ? Math.clamp(Math.round(10 * Individuals.shape(entity, BUILD, 1f)), 5, 15) : 0;
        CowShape.Kind kind = kind(entity);
        // La champinaca tiene el color de su seta y siempre cuernos
        if (kind != CowShape.Kind.COW) return new CowShape.Key(seed, growth, kind, CowCoat.Color.MARRON, CowCoat.Pattern.MANCHAS, true, build);
        return new CowShape.Key(seed, growth, kind, coat.color(), coat.pattern(), coat.horned(), build);
    }

    private static CowLooks.Look look(CreatureAnimState st) {
        return st != null && st.species instanceof Mine mine ? mine.look : null;
    }

    private static CowLooks.Look lookOf(LivingEntityRenderState state) {
        return look(state.getGeckolibData(CreatureAnimatable.STATE));
    }

    @Override
    protected Identifier modelFor(S state) {
        CowLooks.Look look = lookOf(state);
        return look == null ? null : look.id;
    }

    @Override
    protected Identifier texture(S state) {
        CowLooks.Look look = lookOf(state);
        return look == null ? null : look.place.page();
    }

    @Override
    protected float[] feet(AnimProfile profile, CreatureAnimState st) {
        CowLooks.Look look = look(st);
        return look == null ? new float[8] : look.feet;
    }

    @Override
    protected float[][] hooves(CreatureAnimState st) {
        CowLooks.Look look = look(st);
        return look == null ? null : look.hooves;
    }

    /** Hasta que su aspecto esta hecho (unos milisegundos la primera vez) no se dibuja. */
    @Override
    public void submit(S state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.hasGeckolibData(CreatureAnimatable.STATE) && lookOf(state) == null) return;
        state.addGeckolibData(CowModel.SEEN, CowModel.seen(state, poseStack, camera));
        List<EntityRenderState.ShadowPiece> shadow = state.getGeckolibData(SHADOW);
        if (shadow != null && !shadow.isEmpty()) {
            Vec3 middle = middle(state, state.getGeckolibData(CreatureAnimatable.STATE));
            poseStack.pushPose();
            poseStack.translate(middle.x, 0, middle.z);
            collector.submitShadow(poseStack, state.shadowRadius, shadow);
            poseStack.popPose();
        }
        super.submit(state, poseStack, collector, camera);
    }

    /** El cuerpo sobresale de la caja del animal. */
    @Override
    protected AABB getBoundingBoxForCulling(E entity, float partialTicks) {
        AABB box = super.getBoundingBoxForCulling(entity, partialTicks);
        return LongBody.of(entity) == null ? box : box.inflate(1.2, 0.3, 1.2);
    }

    /** La sombra va bajo el centro del cuerpo: se calcula alli y se dibuja en {@link #submit}. */
    @Override
    protected void finalizeRenderState(E entity, S state) {
        CreatureAnimState st = state.getGeckolibData(CreatureAnimatable.STATE);
        if (st == null || st.shift == 0f) {
            super.finalizeRenderState(entity, state);
            return;
        }
        double x = state.x, z = state.z;
        Vec3 middle = middle(state, st);
        state.x += middle.x;
        state.z += middle.z;
        super.finalizeRenderState(entity, state);
        state.x = x;
        state.z = z;
        state.addGeckolibData(SHADOW, List.copyOf(state.shadowPieces));
        state.shadowPieces.clear();
    }

    /** Del animal al centro de su cuerpo. */
    private static Vec3 middle(LivingEntityRenderState state, CreatureAnimState st) {
        return Vec3.directionFromRotation(0f, state.bodyRot).scale(-st.shift / 16f * state.scale);
    }

    @Override
    protected float getShadowRadius(S state) {
        CreatureAnimState st = state.getGeckolibData(CreatureAnimatable.STATE);
        float size = st == null || st.growth < 0 ? 1f : st.growth / (float) AnimSync.GROWN;
        return super.getShadowRadius(state) * (0.55f + 0.45f * size);
    }

    @Override
    protected void speciesBones(S state, BakedGeoModel model, BoneSnapshots snapshots, CreatureAnimState st) {
        if (!(st.species instanceof Mine mine) || mine.look == null) return;
        if (st.lod == CreatureAnimState.LOD_FULL) mine.tail.apply(mine.look, model, snapshots, st);
        else mine.tail.sleep(st);
    }

    /** Las geometrias hechas al vuelo no estan entre los archivos de GeckoLib. */
    private static final class Model extends CreatureGeoModel {
        Model() {
            super("cow");
        }

        @Override
        public BakedGeoModel getBakedModel(Identifier location) {
            BakedGeoModel model = CowLooks.model(location);
            return model != null ? model : super.getBakedModel(location);
        }
    }
}
