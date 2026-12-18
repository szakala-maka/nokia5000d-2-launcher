package org.retro.nokia;

import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;

/** Phone switch files contain [["Nokia Organiser",version],[key,text,status,type?,...],...]. */
final class OrganiserTransfer {
    private static final String NAME="Nokia Organiser", NOTE="org.NOTE", TASK="org.TASK", DAY="org.day.";
    private static final int VERSION=2, MAX_BYTES=512*1024, MAX_ITEMS=2048;
    private final Home a;

    OrganiserTransfer(Home a) { this.a=a; }

    private boolean active(Home.Page page) {
        return page!=null && a.page()==page && !a.isFinishing() && !a.isDestroyed();
    }

    private void background(Home.Page page,String failure,Callable<Runnable> work) {
        if (!active(page)) return;
        new Thread(()->{
            try {
                Runnable done=work.call();
                a.runOnUiThread(()->{ if (active(page)) done.run(); });
            } catch (Exception failed) {
                a.runOnUiThread(()->{ if (active(page)) a.note(failure); });
            }
        },"Organiser transfer").start();
    }

    private static String categories(boolean calendar,boolean notes) {
        return calendar ? (notes?"calendar entries, tasks and notes":"calendar entries and tasks") : "notes";
    }

    void exportFile(boolean calendar,boolean notes) {
        if (!calendar && !notes) { a.note("Select data first"); return; }
        Home.Page page=a.page();
        a.confirm("Save "+categories(calendar,notes)+" as plain text? Anyone with the file can read it.",
                ()->background(page,"Cannot export data",()->{
                    byte[] data=encode(a.prefs().getAll(),calendar,notes);
                    if (data==null) return ()->a.note("No entries to export");
                    return ()->a.createDocument("Organiser.json","application/json",uri->
                            background(page,"Cannot save file",()->{
                                try (OutputStream out=a.getContentResolver().openOutputStream(uri,"wt")) {
                                    if (out==null) throw new IOException();
                                    out.write(data);
                                }
                                return ()->a.note("File saved");
                            }));
                }));
    }

    void importFile(boolean calendar,boolean notes) {
        if (!calendar && !notes) { a.note("Select data first"); return; }
        Home.Page page=a.page();
        a.readDocument(uri->{
            if (!active(page)) return;
            if (!"content".equals(uri.getScheme())) { a.note("Cannot open file"); return; }
            background(page,"Cannot import file",()->{
                Merge merge;
                try (InputStream in=a.getContentResolver().openInputStream(uri)) {
                    if (in==null) throw new IOException();
                    merge=prepare(in,a.prefs().getAll(),calendar,notes);
                }
                return ()->{
                    if (merge.count==0) { a.note("No new entries"); return; }
                    a.confirm("Merge "+merge.count+" new "+(merge.count==1?"item":"items")+" into "+
                            categories(calendar,notes)+"? Existing entries will be kept.",()->{
                        if (!active(page)) return;
                        SharedPreferences prefs=a.prefs();
                        if (!merge.unchanged(prefs.getAll())) { a.note("Data changed. Try again"); return; }
                        SharedPreferences.Editor edit=prefs.edit();
                        merge.after.forEach(edit::putString);
                        edit.apply();
                        if (calendar) CalendarAlerts.schedule(a);
                        a.note("Imported: "+merge.count);
                    });
                };
            });
        });
    }

    private static void require(boolean valid) throws IOException {
        if (!valid) throw new IOException("Invalid or oversized organiser data");
    }

    private static boolean day(String key) {
        if (!key.startsWith(DAY) || key.length()!=DAY.length()+10) return false;
        try {
            LocalDate date=LocalDate.parse(key.substring(DAY.length()));
            return date.getYear()>0 && key.equals(DAY+date);
        } catch (DateTimeException bad) { return false; }
    }

    // Android's JSONTokener accepts comments, unquoted strings and more. Check the
    // flat grammar and row count before handing any input to its recursive parser.
    private static final String WS="[ \\t\\r\\n]*+";
    private static final String STRING="\"(?:[^\"\\\\\\x00-\\x1f]++|\\\\(?:[\"\\\\/bfnrt]|u[0-9a-fA-F]{4}))*+\"";
    private static final String FIELD="(?:"+STRING+"|-1|0|[1-9][0-9]{0,3})"+WS;
    private static final Pattern ROW=Pattern.compile(WS+"\\["+WS+FIELD+"(?:,"+WS+FIELD+"){1,16}\\]"+WS);

    private static JSONArray parse(String json,int limit) throws IOException,JSONException {
        int start=0,end=json.length();
        while (start<end && " \t\r\n".indexOf(json.charAt(start))>=0) start++;
        while (end>start && " \t\r\n".indexOf(json.charAt(end-1))>=0) end--;
        require(end-start>=2 && json.charAt(start)=='[' && json.charAt(end-1)==']');
        start++;
        end--;
        Matcher row=ROW.matcher(json);
        int count=0;
        while (start<end) {
            count++;
            require(count<=limit && row.region(start,end).lookingAt());
            start=row.end();
            if (start==end) break;
            require(json.charAt(start)==',' && start+1<end);
            start++;
        }
        return new JSONArray(json);
    }

    private static int number(JSONArray row,int index) throws IOException {
        Object value=row.opt(index);
        require(value instanceof Integer);
        return (Integer)value;
    }

    private static JSONArray entry(String key,JSONArray row,int offset) throws IOException,JSONException {
        boolean event=!NOTE.equals(key) && !TASK.equals(key);
        int size=row.length()-offset;
        require(size==2 || (event && (size==3 || size==CalendarEntry.COLUMNS)));
        Object value=row.opt(offset);
        require(value instanceof String);
        String text=(String)value;
        require(text.length()<=(NOTE.equals(key)?3000:8192) && !text.trim().isEmpty()
                && StandardCharsets.UTF_8.newEncoder().canEncode(text));
        int status=number(row,offset+1);
        if (event) require(status>=-1 && status<1440);
        else require(status==0 || (TASK.equals(key) && status==1));
        JSONArray result=new JSONArray().put(text).put(status);
        if (size>=3) {
            int type=number(row,offset+2);
            require(type>=0 && type<6);
            result.put(type);
            if (size==CalendarEntry.COLUMNS) {
                for (int j=3;j<size;j++) result.put(row.get(offset+j));
                require(result.optString(3).length()<=8192 &&
                        StandardCharsets.UTF_8.newEncoder().canEncode(result.optString(3)));
                try { CalendarEntry.decode(LocalDate.parse(key.substring(DAY.length())),result); }
                catch (RuntimeException bad) { throw new IOException("Invalid calendar entry"); }
            }
        }
        return result;
    }

    static byte[] encode(Map<String,?> prefs,boolean calendar,boolean notes) throws IOException,JSONException {
        JSONArray file=new JSONArray().put(new JSONArray().put(NAME).put(1));
        int remaining=MAX_BYTES;
        for (String key:prefs.keySet()) {
            if (!(notes && NOTE.equals(key)) && !(calendar && (TASK.equals(key) || day(key)))) continue;
            Object value=prefs.get(key);
            require(value instanceof String);
            String saved=(String)value;
            remaining-=saved.length();
            require(remaining>=0);
            JSONArray rows=parse(saved,MAX_ITEMS+1-file.length());
            for (int i=0;i<rows.length();i++) {
                JSONArray row=entry(key,rows.getJSONArray(i),0);
                if (row.length()==CalendarEntry.COLUMNS)
                    file.put(0,new JSONArray().put(NAME).put(VERSION));
                JSONArray item=new JSONArray().put(key);
                for (int j=0;j<row.length();j++) item.put(row.get(j));
                file.put(item);
            }
        }
        if (file.length()==1) return null;
        byte[] bytes=file.toString().getBytes(StandardCharsets.UTF_8);
        require(bytes.length<=MAX_BYTES);
        return bytes;
    }

    static final class Merge {
        private final Map<String,String> before=new HashMap<>();
        final Map<String,String> after=new LinkedHashMap<>();
        int count;

        boolean unchanged(Map<String,?> prefs) {
            for (String key:after.keySet())
                if (!java.util.Objects.equals(before.get(key),prefs.get(key))) return false;
            return true;
        }
    }

    // Old calendar rows without a type are reminders.
    private static String identity(JSONArray row) {
        if (row.length()==CalendarEntry.COLUMNS) return "series:"+row;
        return row.optInt(1)+":"+row.optInt(2,0)+":"+row.optString(0);
    }

    static Merge prepare(InputStream in,Map<String,?> prefs,boolean calendar,boolean notes)
            throws IOException,JSONException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        byte[] buffer=new byte[8192];
        int n;
        while ((n=in.read(buffer))!=-1) {
            require(n>0 && bytes.size()+n<=MAX_BYTES);
            bytes.write(buffer,0,n);
        }
        String json=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
        JSONArray file=parse(json,MAX_ITEMS+1);
        JSONArray header=file.getJSONArray(0);
        int version=number(header,1);
        require(header.length()==2 && NAME.equals(header.opt(0)) && (version==1 || version==VERSION));
        boolean series=false;
        Map<String,JSONArray> incoming=new LinkedHashMap<>();
        for (int i=1;i<file.length();i++) {
            JSONArray item=file.getJSONArray(i);
            String key=item.optString(0);
            require(NOTE.equals(key) || TASK.equals(key) || day(key));
            JSONArray row=entry(key,item,1);
            if (row.length()==CalendarEntry.COLUMNS) series=true;
            if (NOTE.equals(key)?notes:calendar) incoming.computeIfAbsent(key,k->new JSONArray()).put(row);
        }

        require(series==(version==VERSION));
        Merge merge=new Merge();
        int remaining=MAX_BYTES;
        for (Map.Entry<String,JSONArray> group:incoming.entrySet()) {
            String key=group.getKey();
            Object old=prefs.get(key);
            require(old==null || old instanceof String);
            String original=(String)old;
            String saved=original==null?"[]":original;
            remaining-=saved.length();
            require(remaining>=0);
            JSONArray rows=parse(saved,MAX_ITEMS);
            Set<String> seen=new HashSet<>();
            for (int i=0;i<rows.length();i++) seen.add(identity(entry(key,rows.getJSONArray(i),0)));
            int prior=rows.length();
            JSONArray additions=group.getValue();
            for (int i=0;i<additions.length();i++) {
                JSONArray row=additions.getJSONArray(i);
                if (seen.add(identity(row))) rows.put(row);
            }
            if (rows.length()==prior) continue;
            require(rows.length()<=MAX_ITEMS);
            String updated=rows.toString();
            require(updated.getBytes(StandardCharsets.UTF_8).length<=MAX_BYTES);
            merge.before.put(key,original);
            merge.after.put(key,updated);
            merge.count+=rows.length()-prior;
        }
        return merge;
    }
}
