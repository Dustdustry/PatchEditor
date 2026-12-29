package dustdustry.patcheditor.modifier;

import dustdustry.patcheditor.core.*;
import dustdustry.patcheditor.core.EditorList.*;
import arc.audio.*;
import arc.func.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;
import arc.util.serialization.Jval.*;
import mindustry.ctype.*;
import mindustry.entities.*;
import mindustry.entities.Units.*;
import mindustry.entities.bullet.*;
import mindustry.entities.part.DrawPart.*;
import mindustry.entities.units.*;
import mindustry.graphics.*;
import mindustry.type.*;
import mindustry.type.weapons.*;
import mindustry.world.*;
import mindustry.world.meta.*;

import static dustdustry.patcheditor.modifier.ValueModifier.*;

/**
 * @author minri2
 * Create by 2024/2/16
 */
public class NodeModifier{
    public static final Seq<ModifierConfig> modifyConfig = new Seq<>();
    public static final Seq<Class<?>> valueToObjectTypes = Seq.with(Effect.class);

    static {
        modifyConfig.addAll(
        // field specific first
        /** TODO:
         * {@link BasicBulletType#load()}
         * {@link PointLaserBulletType#load()}
         * {@link SapBulletType#load()}
         * {@link Weapon#load()}
         * {@link RepairBeamWeapon#load()}
         */
        new ModifierConfig(WeaponNameModifier::new, String.class).fieldOf(Weapon.class, "name"),

        // enum
        new ModifierConfig(() -> new EnumModifier(UnitConstructorType.values()), UnitConstructorType.class),
        new ModifierConfig(() -> new EnumModifier(BlockFlag.values()), BlockFlag.class),
        new ModifierConfig(() -> new EnumModifier(EditorList.getSubTypeNames(AIController.class)), AIController.class),
        new ModifierConfig(() -> new EnumModifier(EditorList.getVisibilityList()), BuildVisibility.class),
        new ModifierConfig(() -> new EnumModifier(EditorList.getInterpList()), Interp.class),
        new ModifierConfig(() -> new EnumModifier(EditorList.getAttributeList()), Attribute.class),
        new ModifierConfig(() -> new EnumModifier(EditorList.getSortfList()), Sortf.class),
        new ModifierConfig(() -> new EnumModifier(Category.values()), Category.class),
        new ModifierConfig(() -> new EnumModifier(BlockGroup.values()), BlockGroup.class),
        new ModifierConfig(() -> new EnumModifier(EditorList.getCacheLayerNames()), CacheLayer.class),

        new ModifierConfig(EffectModifier::new, Effect.class),
        new ModifierConfig(PartProgressModifier::new, PartProgress.class).objectForm(),

        new ModifierConfig(ColorModifier::new, Color.class),
        new ModifierConfig(ContentTypeModifier::new, MappableContent.class),
        new ModifierConfig(BooleanModifier::new, Boolean.class, boolean.class),

        new ModifierConfig(SoundModifier::new, Sound.class),
        new ModifierConfig(TextureRegionModifier::new, TextureRegion.class),
        new ModifierConfig(StringModifier::new, String.class),
        new ModifierConfig(NumberModifier::new, Number.class,
        byte.class, short.class, int.class, long.class, float.class, double.class)
        );
    }

    public static DataModifier<?> getModifier(ObjectNode node){
        if(canModify(node)){
            Class<?> type = node.type;
            for(ModifierConfig config : modifyConfig){
                if(config.canModify(node, type)) return config.getModifier();
            }
        }
        return null;
    }

    public static DataModifier<?> getModifier(EditorNode node){
        if(canModify(node.getObjNode())){
            Class<?> type = node.getObjNode().type;
            for(ModifierConfig config : modifyConfig){
                if(config.canModify(node, type)) return config.getModifier();
            }
        }
        return null;
    }

    public static int getModifierIndex(ObjectNode node){
        if(canModify(node)){
            int i = 0;
            Class<?> type = node.type;
            for(ModifierConfig config : modifyConfig){
                if(config.canModify(node, type)) return i;
                i++;
            }
        }
        return -1;
    }

    public static boolean canModify(ObjectNode node){
        return node != null && node.hasSign(ModifierSign.MODIFY);
    }

    public static @Nullable Jtype valueTypeOf(ObjectNode node){
        DataModifier<?> modifier = getModifier(node);
        return modifier instanceof ValueModifier<?> valueModifier ? valueModifier.getValueType() : null;
    }

    public static boolean isComplexType(ObjectNode node){
        return node != null && PatchJsonIO.typeOverrideable(node.type)
        && valueToObjectTypes.contains(c -> c.isAssignableFrom(node.type));
    }

    public static class ModifierConfig{
        public final Seq<Class<?>> modifierTypes = new Seq<>();
        private final Prov<DataModifier<?>> prov;

        private @Nullable Boolf<ObjectNode> nodeCheck;
        private boolean objectForm;

        public ModifierConfig(Prov<DataModifier<?>> prov, Seq<Class<?>> types){
            this.prov = prov;
            modifierTypes.addAll(types);
        }

        public ModifierConfig(Prov<DataModifier<?>> prov, Class<?>... types){
            this.prov = prov;
            modifierTypes.addAll(types);
        }

        public boolean canModify(ObjectNode node, Class<?> type){
            return (nodeCheck == null || nodeCheck.get(node)) && modifierTypes.contains(c -> c.isAssignableFrom(type));
        }

        public boolean canModify(EditorNode node, Class<?> type){
            return (nodeCheck == null || nodeCheck.get(node.getObjNode()))
                && modifierTypes.contains(c -> c.isAssignableFrom(type))
                && (!node.isObjectForm() || objectForm);
        }

        public ModifierConfig check(Boolf<ObjectNode> extraCheck){
            this.nodeCheck = extraCheck;
            return this;
        }

        public ModifierConfig fieldOf(Class<?> clazz, String name){
            return check(node -> node.getParent() != null && clazz.isAssignableFrom(node.getParent().type) && name.equals(node.name));
        }

        public ModifierConfig objectForm(){
            this.objectForm = true;
            return this;
        }

        public DataModifier<?> getModifier(){
            return prov.get();
        }

        @Override
        public String toString(){
            return "ModifierConfig{" +
            "modifierTypes=" + modifierTypes +
            '}';
        }
    }
}
