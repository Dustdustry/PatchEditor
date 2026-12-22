package dustdustry.patcheditor.core;

import arc.graphics.*;
import arc.struct.*;
import arc.util.*;
import arc.util.serialization.*;
import mindustry.*;
import mindustry.ctype.*;

import java.lang.reflect.*;

public class ObjectExample{
    private static final ObjectMap<Class<?>, Object> exampleMap = new ObjectMap<>();

    public static Object getExample(Class<?> base){
        return getExample(base, base, false);
    }

    public static Object getExample(Class<?> base, Class<?> type){
        return getExample(base, type, false);
    }

    public static Object getExample(Class<?> base, Class<?> type, boolean newContent){
        if(type == float.class || type == Float.class) return 0f;
        if(type == double.class || type == Double.class) return 0d;
        if(type == boolean.class || type == Boolean.class) return false;
        if(type == short.class || type == Short.class) return (short)0;
        if(type == byte.class || type == Byte.class) return (byte)0;
        if(type == char.class || type == Character.class) return '\0';
        if(type.isArray()) return Array.newInstance(type.getComponentType(), 0);
        if(type == Color.class) return Color.white;

        type = PatchJsonIO.resolveType(type);

        Object example = exampleMap.get(type);
        if(example != null) return example;

        base = PatchJsonIO.getTypeParser(base);
        if(MappableContent.class.isAssignableFrom(type)){
            if(newContent){
                example = getContentExample(type);

                // Return null if initialization of the new content fails.
                if(example == null){
                    return null;
                }
            }else{
                ContentType contentType = PatchJsonIO.classContentType(type);
                if(contentType == null) return null;
                Seq<Content> contents = Vars.content.getBy(contentType);
                if(contents.isEmpty()) return null;
                example = contents.first();
            }
        }

        if(example == null){
            JNode value = JNode.object();
            value.addChild(JNode.of("type", PatchJsonIO.getTypeName(type)));

            try{
                Json parserJson = PatchJsonIO.getParser().getJson();
                // Invoke internalRead to skip null fields checking.
                example = Reflect.invoke(parserJson, "internalRead",
                new Object[]{base, null, PatchJsonIO.asParserTree(value), null},
                Class.class, Class.class, JsonValue.class, Class.class);
            }catch(Exception ignored){
                return null;
            }
        }

        exampleMap.put(type, example);
        return example;
    }

    private static Object getContentExample(Class<?> type){
        MappableContent content;
        try{
            Constructor<?> cons = type.getConstructor(String.class);
            content = (MappableContent)cons.newInstance("patch-editor-example");
        }catch(Exception e){
            Log.err(e);
            return null;
        }

        Vars.content.remove(content);
        return content;
    }
}
