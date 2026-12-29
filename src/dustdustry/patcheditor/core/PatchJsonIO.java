package dustdustry.patcheditor.core;

import dustdustry.patcheditor.core.resolve.*;
import dustdustry.patcheditor.modifier.*;
import arc.*;
import arc.audio.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;
import arc.util.serialization.*;
import arc.util.serialization.Json.*;
import arc.util.serialization.Jval.*;
import mindustry.content.*;
import mindustry.ctype.*;
import mindustry.entities.*;
import mindustry.entities.part.DrawPart.*;
import mindustry.entities.Units.*;
import mindustry.entities.abilities.*;
import mindustry.entities.bullet.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.mod.*;
import mindustry.type.*;
import mindustry.world.meta.*;

import java.lang.reflect.*;

public class PatchJsonIO{
    public static final boolean debug = false;

    public static final int simplifySingleCount = 3;

    private static ContentParser parser;
    public static final String appendPrefix = "#ADD_";

    private static ObjectMap<String, ContentType> nameToType;
    public static ObjectMap<Class<?>, ContentType> classContentType;

    private static final ObjectMap<Class<?>, ObjectMap<String, Object>> objectNameMap = ObjectMap.of(
    TextureRegion.class, Core.atlas.getRegions()
    );

    public static final ObjectMap<Class<?>, Class<?>> defaultClassMap = ObjectMap.of(
    Ability.class, ForceFieldAbility.class
    );
    public static final Seq<Class<?>> fixedTypeClasses = Seq.with(
    UnitType.class, ContentType.class,
    ItemStack.class, LiquidStack.class, PayloadStack.class
    );
    public static final ObjectMap<Class<?>, Class<?>> keyFieldsClasses = ObjectMap.of(
    Effect.class, Fx.class,
    BulletType.class, Bullets.class,
    BlockFlag.class, BlockFlag.class,
    BuildVisibility.class, BuildVisibility.class,
    Sound.class, Sounds.class,
    Sortf.class, UnitSorts.class,
    Interp.class, Interp.class,
    PartProgress.class, PartProgress.class,
    Blending.class, Blending.class,
    CacheLayer.class, CacheLayer.class
    );

    // internal key name
    public static String getKeyName(Object object){
        if(object == null) return "null";
        if(object instanceof MappableContent mc) return mc.name;
        if(object instanceof Enum<?> e) return e.name();
        if(object instanceof Class<?> clazz) return clazz.getName();
        if(object instanceof TextureRegion region){
            String key = Core.atlas.getRegionMap().findKey(region, true);
            return key == null ? "error" : key;
        }

        Class<?> type = keyFieldsClasses.keys().toSeq().find(c -> c.isAssignableFrom(object.getClass()));
        if(type != null){
            String buildIn = getKeyEntryMap(type).findKey(object, true);
            if(buildIn != null) return buildIn;
        }

        return String.valueOf(object);
    }

    public static <T> ObjectMap<String, T> getKeyEntryMap(Class<T> type){
        return getKeyEntryMap(type, keyFieldsClasses.get(type, type));
    }

    @SuppressWarnings("unchecked")
    public static <T> ObjectMap<String, T> getKeyEntryMap(Class<T> type, Class<?> declare){
        if(declare == null) return null;

        ObjectMap<String, Object> map = objectNameMap.get(declare);
        if(map != null) return (ObjectMap<String, T>)map;

        map = Seq.select(declare.getFields(), f -> type.isAssignableFrom(f.getType())).asMap(Field::getName, Reflect::get);
        objectNameMap.put(declare, map);
        return (ObjectMap<String, T>)map;
    }

    // internal type name
    public static String getTypeName(Class<?> clazz){
        String key = ClassMap.classes.findKey(clazz, true);
        return key != null ? key : clazz.getName();
    }

    public static ContentParser getParser(){
        if(parser == null) parser = Reflect.get(DataPatcher.class, "parser");
        return parser;
    }

    public static OrderedMap<String, FieldMetadata> getFields(Class<?> type){
        return getParser().getJson().getFields(type);
    }

    public static ObjectMap<String, ContentType> getNameToType(){
        if(nameToType == null) nameToType = Reflect.get(DataPatcher.class, "nameToType");
        return nameToType;
    }

    public static ContentType classContentType(Class<?> type){
        if(type == null) return null;

        if(classContentType == null){
            classContentType = new ObjectMap<>();
            for(ContentType contentType : ContentType.all){
                if(contentType.contentClass != null){
                    classContentType.put(contentType.contentClass, contentType);
                }
            }
        }

        return classContentType.get(type);
    }

    public static boolean overrideable(Class<?> type){
        return !(type.isPrimitive() || type == String.class // String is regarded as primitive type in json
        || Reflect.isWrapper(type) || ClassHelper.isMap(type)); // map is unable to override
    }

    public static boolean typeOverrideable(Class<?> type){
        return overrideable(type) && !(ClassHelper.isArrayLike(type) || fixedTypeClasses.contains(c -> c.isAssignableFrom(type)));
    }

    public static Class<?> resolveType(@Nullable String typeJson){
        return typeJson != null && ClassMap.classes.containsKey(typeJson) ? resolveType(ClassMap.classes.get(typeJson)) : null;
    }

    public static Class<?> resolveType(Class<?> type){
        if(type.isPrimitive() || ClassHelper.isArray(type)) return type;

        int typeModifiers = type.getModifiers();
        if(!Modifier.isAbstract(typeModifiers) && !Modifier.isInterface(typeModifiers)) return type;

        Class<?> defaultType = defaultClassMap.get(type);
        if(defaultType != null) return defaultType;

        return type;
    }

    /** Get available type in ContentParser#classParsers */
    public static Class<?> getTypeParser(Class<?> type){
        if(type.isPrimitive()) return type;

        Class<?> toppest = type;

        Class<?> current = type;
        while(current != Object.class){
            if(ClassMap.classes.findKey(current, true) != null) toppest = current;
            current = current.getSuperclass();
        }

        return toppest;
    }

    // For stimulating patched result.
    public static Object cloneObject(Object object){
        if(object instanceof ItemStack stack) return new ItemStack(stack.item, stack.amount);
        if(object instanceof LiquidStack stack) return new LiquidStack(stack.liquid, stack.amount);
        if(object instanceof PayloadStack stack) return new PayloadStack(stack.item, stack.amount);
        return null;
    }

    public static Object parseJsonObject(PatchNode patchNode, ObjectNode objectNode, Object original){
        Json json = PatchJsonIO.getParser().getJson();
        try{
            Class<?> type = objectNode.type;
            if(patchNode.value != null){
                Class<?> resolvedType = PatchJsonIO.resolveType(patchNode.value);
                if(resolvedType != null) return resolvedType;
            }

            JNode value = JsonTransform.toJsonTree(patchNode);
            if(patchNode.value != null) return readValue(type, objectNode.elementType, value);

            Object copied = PatchJsonIO.cloneObject(original);
            if(copied == null) return readValue(type, objectNode.elementType, value);

            // stimulate patch applying
            applyFields(json, copied, value);
            return copied;
        }catch(Exception e){
            return null;
        }
    }

    public static <T> T readValue(Class<T> type, Class<?> elementType, JNode value){
        return getParser().getJson().fromJson(type, elementType, value.toJson());
    }

    public static Object asParserTree(JNode value){
        return getParser().getJson().fromJson(null, value.toJson());
    }

    private static void applyFields(Json json, Object target, JNode value){
        ObjectMap<String, FieldMetadata> fields = json.getFields(target.getClass());

        for(JNode child : value){
            if(child.name == null) continue;

            FieldMetadata metadata = fields.get(child.name.replace(" ", "_"));
            if(metadata == null) continue;

            Reflect.set(target, metadata.field, json.fromJson(metadata.field.getType(), metadata.elementType, child.toJson()));
        }
    }

    public static void parseJson(ObjectNode objectNode, PatchNode patchNode, String patch){
        JNode value = JNode.of(Jval.read(patch));
        JsonTransform.extractDotSyntax(value);
        JsonTransform.desugarJson(objectNode, value);
        parseJson(objectNode, patchNode, value, objectNode.getResolutionStrategy());
    }

    /**
     * Parses an append snippet against an array node: a list payload becomes one element per entry,
     * anything else is a single element. Empty if the node has no element type to append.
     */
    public static Seq<PatchNode> parseElements(ObjectNode objectNode, String patch){
        if(objectNode == null || objectNode.elementType == null) return new Seq<>();

        ObjectNode elementNode = ObjectResolver.getTemplate(objectNode.elementType, objectNode.getResolutionStrategy());

        PatchNode sourceNode = new PatchNode(objectNode.name);
        parseJson(Jval.read(patch).isArray() ? objectNode : elementNode, sourceNode, patch);

        Seq<PatchNode> elements = new Seq<>();
        if(sourceNode.type == Jtype.array){
            for(PatchNode child : sourceNode.children.values()){
                elements.add(child);
            }
        }else{
            elements.add(sourceNode);
        }
        return elements;
    }

    public static void parseJson(ObjectNode objectNode, PatchNode patchNode, JNode value, ResolutionStrategy strategy){
        // sign is seen as attribute in PatchNode, not a node
        if(!value.isValue() && value.has(ModifierSign.PLUS.sign)){
            JNode plusValue = value.remove(ModifierSign.PLUS.sign);

            int i = 0;
            if(plusValue.isArray()){
                // patchNode('+': [{}, ""]) -> multiple append
                ObjectNode template = objectNode == null ? null : ObjectResolver.getTemplate(objectNode.elementType, objectNode.getResolutionStrategy());
                for(JNode childValue : plusValue){
                    PatchNode childNode = patchNode.getOrCreate(appendPrefix + i++);
                    if(debug) Log.info("'@' got sign @", childNode.getPath(), childNode.sign);
                    parseJson(template, childNode, childValue, strategy);
                    childNode.sign = ModifierSign.PLUS;
                }
            }else if(plusValue.isObject()){
                // patchNode('+': {}) -> single append
                PatchNode childNode = patchNode.getOrCreate(appendPrefix + i);
                childNode.sign = ModifierSign.PLUS;
                if(debug) Log.info("'@' got sign @", childNode.getPath(), childNode.sign);
                ObjectNode template = objectNode == null ? null : ObjectResolver.getTemplate(objectNode.elementType, objectNode.getResolutionStrategy());
                parseJson(template, childNode, plusValue, strategy);
            }

            if(value.isEmpty()){
                value.remove();
                return;
            }
        }

        if(value.isArray()){
            // patchNode('array': []) -> override array.
            int i = 0;
            ObjectNode template = null;
            if(objectNode != null && objectNode.elementType != null){
                template = ObjectResolver.getTemplate(objectNode.elementType, strategy);
            }

            for(JNode childValue : value){
                PatchNode childNode = patchNode.getOrCreate("" + i++);
                parseJson(template, childNode, childValue, strategy);
                childNode.sign = ModifierSign.PLUS;
            }
            patchNode.type = Jtype.array;
            patchNode.sign = ModifierSign.MODIFY;
            return;
        }

        if(value.isValue()) patchNode.value = value.asString();
        patchNode.type = value.type();

        if(value.isValue()) return;

        for(JNode childValue : value){
            String name = childValue.name;

            ObjectNode childObj = objectNode == null ? null : objectNode.getOrResolve(name);
            PatchNode childNode = patchNode.getOrCreate(name);

            if(childValue.has("type") && (childObj == null || overrideable(childObj.type))){
                Class<?> type = resolveType(childValue.getString("type"));
                if(type != null && (childObj == null || childObj.type.isAssignableFrom(type)) && typeOverrideable(type)){
                    childObj = ObjectResolver.getTemplate(type, strategy);
                }
            }

            // override sign assign
            if(childObj != null && (overrideable(childObj.type) && childObj.object == null || typeOverrideable(childObj.type) && childValue.has("type"))){
                childNode.sign = ModifierSign.MODIFY;
                if(debug) Log.info("'@' got sign '@'", childNode.getPath(), childNode.sign);
            }

            // map sign assign
            if(objectNode != null && ClassHelper.isMap(objectNode.type)){
                if(childValue.isValue() && ModifierSign.REMOVE.sign.equals(childValue.asString())){
                    // patchNode('map': {xxx: '-'}) -> remove the key
                    childNode.sign = ModifierSign.REMOVE;
                }else{
                    // patchNode('map': {}) -> modify(override) or append key
                    Object key = readValue(objectNode.keyType, null, JNode.of(null, childValue.name));
                    if(key != null && !MapLike.contains(objectNode.object, key)){
                        childNode.sign = ModifierSign.PLUS;
                        if(debug) Log.info("'@' got sign '@'", childNode.getPath(), childNode.sign);
                    }
                }
            }

            // patchNode('array': {}) -> normal modify(override) do nothing
            parseJson(childObj, childNode, childValue, strategy);
        }
    }

    public static void toPatchNode(ProgressBuilder builder, PatchNode node){
        if(builder.isConstantBase()){
            node.type = Jtype.number;
            node.value = String.valueOf(builder.base.get(new PartParams()));
            return;
        }

        String keyName = PatchJsonIO.getKeyName(builder.base);
        if(keyName == null) throw new IllegalArgumentException("Base is not a named constant");

        if(builder.ops.isEmpty()){
            node.value = keyName;
            return;
        }

        node.getOrCreate("type").value = keyName;
        PatchNode opsNode = node.getOrCreate("ops");
        opsNode.type = Jtype.array;
        int i = 0;
        for(ProgressBuilder.Op op : builder.ops){
            PatchNode opNode = opsNode.getOrCreate(String.valueOf(i));
            opNode.getOrCreate("op").value = op.name;

            for(var entry : op.params.entries()){
                Object val = entry.value;
                PatchNode paramNode = opNode.getOrCreate(entry.key);
                if(val instanceof Number){
                    paramNode.value = val.toString();
                    paramNode.type = Jtype.number;
                }else if(val instanceof PartProgress p){
                    if(p instanceof ProgressBuilder other){
                        toPatchNode(other, paramNode);
                    }else{
                        String name = PatchJsonIO.getKeyName(p);
                        if(name == null || name.equals(p.toString()))
                            throw new IllegalArgumentException("Nested PartProgress is not a named constant or ProgressBuilder");
                        paramNode.value = name;
                        paramNode.type = Jtype.string;
                    }
                }else if(val instanceof Interp interp){
                    paramNode.value = PatchJsonIO.getKeyName(interp);
                    paramNode.type = Jtype.string;
                }else{
                    paramNode.value = String.valueOf(val);
                    paramNode.type = Jtype.string;
                }
            }
            i++;
        }
    }

    /** Copy from {@link ContentParser}. This is a bad idea but there is no way to track the operations. */
    public static ProgressBuilder parseProgressBuilder(JNode data){
        if(data.isString()) return new ProgressBuilder(Reflect.get(PartProgress.class, data.asString()));
        if(data.isNumber()) return new ProgressBuilder(data.asFloat());

        PartProgress base = Reflect.get(PartProgress.class, data.getString("type"));
        ProgressBuilder builder = new ProgressBuilder(base);

        JNode opval =
        data.has("operation") ? data.get("operation") :
        data.has("op") ? data.get("op") : null;

        //no singular operation, check for multi-operation
        if(opval == null){
            JNode opsVal =
            data.has("operations") ? data.get("operations") :
            data.has("ops") ? data.get("ops") : null;

            if(opsVal != null){
                if(!opsVal.isArray()) throw new RuntimeException("Chained PartProgress operations must be an array.");
                int i = 0;
                while(true){
                    JNode val = opsVal.get(i);
                    if(val == null) break;
                    JNode op = val.has("operation") ? val.get("operation") :
                    val.has("op") ? val.get("op") : null;

                    builder = Reflect.invoke(ContentParser.class, getParser(), "parseProgressOp",
                    new Object[]{builder, op.asString(), asParserTree(val)},
                    PartProgress.class, String.class, JsonValue.class);
                    i++;
                }
            }

            return builder;
        }

        //this is the name of the method to call
        String op = opval.asString();
        return Reflect.invoke(ContentParser.class, getParser(), "parseProgressOp",
        new Object[]{builder, op, asParserTree(data)},
        PartProgress.class, String.class, JsonValue.class);
    }
}
