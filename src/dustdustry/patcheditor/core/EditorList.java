package dustdustry.patcheditor.core;

import arc.*;
import arc.audio.*;
import arc.graphics.*;
import arc.math.*;
import arc.struct.*;
import arc.struct.ObjectMap.*;
import arc.util.*;
import mindustry.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.entities.Units.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.logic.LogicFx.*;
import mindustry.mod.*;
import mindustry.type.*;
import mindustry.world.meta.*;
import mindustry.entities.part.DrawPart.*;

import java.lang.reflect.*;
import java.util.*;

public class EditorList{
    private static final ObjectMap<Class<?>, Seq<String>> subTypeMap = new ObjectMap<>();

    // Read only. Do not hold the reference.
    private static Seq<Weapon> weaponList;

    private static Seq<String> visibilityList, interpList, attributeList, sortfList, partProgressList;
    private static Seq<ColorEntry> colorList;
    private static Seq<Field> partProgressFields, interpFields;
    private static Seq<EffectEntry> effectList;
    private static Seq<SoundEntry> soundFields;

    public static Seq<Weapon> getWeapons(){
        if(weaponList == null){
            ObjectSet<String> nameSet = new ObjectSet<>();
            weaponList = Vars.content.units().flatMap(unit -> unit.weapons).retainAll(w -> nameSet.add(w.name));
        }
        return weaponList;
    }

    public static Seq<String> getSubTypeNames(Class<?> clazz){
        Seq<String> typeNames = subTypeMap.get(clazz, Seq::new);
        if(typeNames.isEmpty()){
            for(Entry<String, Class<?>> entry : ClassMap.classes){
                if(clazz.isAssignableFrom(entry.value)){
                    typeNames.add(entry.key);
                }
            }
        }
        return typeNames;
    }

    public static UnitConstructorType getUnitTypeName(Class<?> type){
        for(UnitConstructorType consType : UnitConstructorType.values()){
            if(consType.type.isAssignableFrom(type)) return consType;
        }
        return UnitConstructorType.flying;
    }

    public static Seq<String> getVisibilityList(){
        if(visibilityList == null){
            visibilityList = PatchJsonIO.getKeyEntryMap(BuildVisibility.class).keys().toSeq();
        }
        return visibilityList;
    }

    public static Seq<String> getInterpList(){
        if(interpList == null){
            interpList = getInterpFields().map(Field::getName);
        }
        return interpList;
    }

    public static Seq<String> getSortfList(){
        if(sortfList == null){
            sortfList = PatchJsonIO.getKeyEntryMap(Sortf.class).keys().toSeq();
        }
        return sortfList;
    }

    public static Seq<String> getPartProgressList(){
        if(partProgressList == null){
            partProgressList = getPartProgressFields().map(Field::getName);
        }
        return partProgressList;
    }

    public static Seq<Field> getPartProgressFields(){
        if(partProgressFields == null){
            partProgressFields = Seq.with(PartProgress.class.getFields()).select(f -> f.getType() == PartProgress.class);
        }
        return partProgressFields;
    }

    public static Seq<Field> getInterpFields(){
        if(interpFields == null){
            interpFields = Seq.with(Interp.class.getFields()).select(f -> Interp.class.isAssignableFrom(f.getType()));
        }
        return interpFields;
    }

    public static Seq<String> getAttributeList(){
        if(attributeList == null){
            attributeList = Attribute.map.keys().toSeq();
        }

        return attributeList;
    }

    public static Seq<ColorEntry> getColorList(){
        if(colorList == null){
            ObjectMap<String, Color> map = new ObjectMap<>();

            for(var entry : Colors.getColors()){
                map.put(entry.key.toLowerCase(), entry.value);
            }

            for(Field field : Seq.with(Pal.class.getFields())){
                map.put(field.getName().toLowerCase(), Reflect.get(field));
            }

            colorList = new Seq<>();
            for(var entry : map){
                colorList.add(new ColorEntry(entry.key, entry.value));
            }

            colorList.sortComparing(e -> e.name);
        }
        return colorList;
    }

    public static Seq<EffectEntry> getEffectList(){
        if(effectList == null){
            effectList = Seq.select(Fx.class.getFields(), f -> f.getType() == Effect.class).map(f -> new EffectEntry(Reflect.get(f)).name(f.getName()));
            effectList.sortComparing(e -> e.name);
        }
        return effectList;
    }

    // Sound list is a mutable
    public static Seq<SoundEntry> getSoundEntries(){
        if(soundFields == null){
            soundFields = new Seq<>();
            for(var entry : PatchJsonIO.getKeyEntryMap(Sound.class)){
                soundFields.add(new SoundEntry(entry.key, entry.value));
            }
        }

        ObjectSet<SoundEntry> entries = new ObjectSet<>();
        entries.addAll(soundFields);
        for(var entry : Core.assets.getAllEntries(Sound.class, new Seq<>())){
            entries.add(new SoundEntry(Strings.getFileNameWithoutExtension(entry.key), entry.value));
        }
        return entries.toSeq();
    }

    public static Seq<String> getCacheLayerNames(){
        return PatchJsonIO.getKeyEntryMap(CacheLayer.class).keys().toSeq();
    }

    public enum UnitConstructorType{
        flying(UnitEntity.class),
        mech(MechUnit.class),
        legs(LegsUnit.class),
        naval(UnitWaterMove.class),
        payload(PayloadUnit.class),
        missile(TimedKillUnit.class),
        tank(TankUnit.class),
        hover(ElevationMoveUnit.class),
        tether(BuildingTetherPayloadUnit.class),
        crawl(CrawlUnit.class);

        public final Class<?> type;

        UnitConstructorType(Class<?> type){
            this.type = type;
        }
    }

    public static class SoundEntry{
        public String name;
        public Sound sound;

        public SoundEntry(String name, Sound sound){
            this.name = name;
            this.sound = sound;
        }

        @Override
        public boolean equals(Object o){
            if(!(o instanceof SoundEntry that)) return false;
            return Objects.equals(name, that.name) && Objects.equals(sound, that.sound);
        }

        @Override
        public int hashCode(){
            return Objects.hash(name, sound);
        }


        @Override
        public String toString(){
            return "SoundEntry{" +
            "name='" + name + '\'' +
            ", sound=" + sound +
            '}';
        }
    }

    public static class ColorEntry{
        public String name;
        public Color color;

        public ColorEntry(String name, Color color){
            this.name = name;
            this.color = color;
        }

        @Override
        public boolean equals(Object object){
            if(!(object instanceof ColorEntry that)) return false;
            return Objects.equals(name, that.name) && Objects.equals(color, that.color);
        }

        @Override
        public int hashCode(){
            return Objects.hash(name, color);
        }

        @Override
        public String toString(){
            return "ColorEntry{" +
            "name='" + name + '\'' +
            ", color=" + color +
            '}';
        }
    }
}
