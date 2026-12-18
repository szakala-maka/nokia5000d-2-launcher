package org.retro.nokia;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.retro.nokia.OrganiserTransfer.*;

/** Run with a real org.json jar before the Android SDK stubs on the JVM classpath. */
public final class OrganiserTransferChecks {
    private static final String NOTE="org.NOTE", TASK="org.TASK", DAY="org.day.2024-02-29";
    private static final String HEADER="[[\"Nokia Organiser\",1]";
    private static final String ITEM=",[\"org.NOTE\",\"one\",0]";

    private static void check(boolean ok,String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Merge read(byte[] file,Map<String,?> prefs,boolean calendar,boolean notes) throws Exception {
        return prepare(new ByteArrayInputStream(file),prefs,calendar,notes);
    }

    private static void invalid(byte[] file,Map<String,?> prefs) throws Exception {
        try {
            read(file,prefs,true,true);
            throw new AssertionError("Accepted invalid input of "+file.length+" bytes");
        } catch (IOException | JSONException expected) {}
    }

    private static void reject(String json) throws Exception {
        invalid(json.getBytes(UTF_8),Map.of());
    }

    private static void rejectExport(String rows) throws Exception {
        try {
            encode(Map.of(NOTE,rows),false,true);
            throw new AssertionError("Export exceeded limit");
        } catch (IOException expected) {}
    }

    public static void main(String[] args) throws Exception {
        String text="Ziua bună ☕ \uD83C\uDF0D\n\"quote\" / \\ end\t[[]],";
        Map<String,Object> source=new LinkedHashMap<>();
        source.put(NOTE,new JSONArray().put(new JSONArray().put(text).put(0)).toString());
        source.put(TASK,"[[\"open\",0],[\"done\",1]]");
        source.put(DAY,"[[\"reminder\",-1],[\"meeting\",1439,5]]");
        source.put("org.day.2024-03-01","[[\"reminder\",-1,0]]");
        source.put("org.day.2023-02-29","[[\"private\",0]]");
        source.put("org.week",true);
        source.put("org.NOTE.extra","private");
        source.put("theme","private");
        byte[] file=encode(source,true,true);
        check(!new String(file,UTF_8).contains("private"),"export leaked unrelated data");
        Merge all=read(file,Map.of(),true,true);
        check(all.count==6 && all.after.size()==4,"wrong round-trip count");
        for (String key:all.after.keySet())
            check(all.after.get(key).equals(source.get(key)),"row changed for "+key);
        check(read(file,all.after,true,true).count==0,"repeat import added rows");
        check(read(file,Map.of(),false,true).after.equals(Map.of(NOTE,source.get(NOTE))),"notes filter");
        Merge calendar=read(file,Map.of(),true,false);
        check(calendar.count==5 && !calendar.after.containsKey(NOTE),"calendar filter");
        check(read(encode(source,true,false),Map.of(),true,true).after.equals(calendar.after),"calendar export");
        check(read(encode(source,false,true),Map.of(),true,true).count==1,"notes export");
        check(encode(source,false,false)==null && read(file,Map.of(),false,false).count==0,"empty filter");

        Map<String,Object> existing=new HashMap<>();
        existing.put(DAY,"[[\"reminder\",-1,0],[\"meeting\",1439,4],[\"meeting\",1,5]]");
        existing.put(TASK,"[[\"done\",0],[\"open\",0],[\"open\",0]]");
        existing.put("theme","kept");
        Merge plan=read(file,existing,true,true);
        check(plan.count==4 && plan.unchanged(existing),"wrong number of additions");
        check(!existing.containsKey(NOTE) && !plan.after.containsKey("theme"),"preview mutated data");
        check(plan.after.get(TASK).equals("[[\"done\",0],[\"open\",0],[\"open\",0],[\"done\",1]]"),
                "existing tasks changed");
        check(plan.after.get(DAY).endsWith(",[\"meeting\",1439,5]]"),"time/type distinction");
        existing.put(NOTE,"[[\"edited\",0]]");
        check(!plan.unchanged(existing),"stale plan");
        existing.remove(NOTE);
        existing.putAll(plan.after);
        check(read(file,existing,true,true).after.isEmpty(),"merge not idempotent");

        byte[] repeated=(HEADER+ITEM.repeat(2048)+"]").getBytes(UTF_8);
        check(read(repeated,Map.of(),true,true).count==1,"duplicate input");
        invalid(repeated,Map.of(NOTE,"corrupt"));
        invalid(repeated,Map.of(NOTE,true));
        reject(HEADER+ITEM.repeat(2049)+"]");
        String small=HEADER+ITEM+"]";
        String exact=small+" ".repeat(512*1024-small.length());
        check(read(exact.getBytes(UTF_8),Map.of(),true,true).count==1,"exact byte limit");
        reject(exact+" ");
        rejectExport("["+"[\"x\",0],".repeat(2048)+"[\"x\",0]]");
        String wide="界".repeat(2996);
        JSONArray local=new JSONArray(),incoming=new JSONArray();
        for (int i=0;i<30;i++) {
            local.put(new JSONArray().put(wide+"a"+i).put(0));
            incoming.put(new JSONArray().put(wide+"b"+i).put(0));
        }
        invalid(encode(Map.of(NOTE,incoming.toString()),false,true),Map.of(NOTE,local.toString()));
        rejectExport("[" + ("[\""+wide+"\",0],").repeat(60)+"[\"x\",0]]");
        reject("[".repeat(100000)+"]".repeat(100000));
        reject(HEADER+ITEM.replace("one","x".repeat(3001))+"]");
        reject(HEADER+ITEM.replace("one","\\n".repeat(100000))+"]");
        byte[] malformed=(HEADER+ITEM+"]").getBytes(UTF_8);
        malformed[malformed.length-6]=(byte)0xff;
        invalid(malformed,Map.of());
        for (String bad:Arrays.asList("", "[]", "[[\"Nokia Organiser\",2]]", "[[\"Nokia Organiser\",\"1\"]]",
                "[[\"Other\",1]]",HEADER+ITEM+",]",HEADER+ITEM+"] extra",HEADER+ITEM,
                HEADER+ITEM.replace("\"one\"","'one'")+"]",HEADER+"/* comment */"+ITEM+"]",
                HEADER+ITEM.replace("one","line\nbreak")+"]",HEADER+ITEM.replace("one","\\uD800")+"]"))
            reject(bad);
        for (String row:Arrays.asList("[\"theme\",\"x\",0]","[\"org.week\",\"x\",0]",
                "[\"org.day.2023-02-29\",\"x\",0]","[\"org.day.0000-01-01\",\"x\",0]",
                "[\"org.day.2024-02-29\",\"x\",1440]","[\"org.day.2024-02-29\",\"x\",-2]",
                "[\"org.day.2024-02-29\",\"x\",0,6]","[\"org.TASK\",\"x\",2]",
                "[\"org.TASK\",\"x\",0,0]","[\"org.NOTE\",\"x\",1]","[\"org.NOTE\",\" \",0]",
                "[\"org.NOTE\",17,0]","[\"org.NOTE\",\"x\",\"0\"]","[\"org.NOTE\",\"x\",0.0]",
                "[\"org.NOTE\",\"x\",00]","[\"org.NOTE\",\"x\",false]","[\"org.NOTE\",\"x\",null]"))
            reject(HEADER+ITEM+","+row+"]");
        System.out.println("Organiser round-trip, filters, merge, duplicate, size and strict format checks passed");
    }
}
