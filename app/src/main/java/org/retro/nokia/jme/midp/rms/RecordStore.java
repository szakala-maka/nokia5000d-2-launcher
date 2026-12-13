package org.retro.nokia.jme.midp.rms;
import org.retro.nokia.jme.JmeRuntime;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

/** Suite-local snapshot. Commit data and next ID together, including after deletions. */
public final class RecordStore {
    private static final Map<File,RecordStore> open=new HashMap<>();
    private final File path;
    private final TreeMap<Integer,byte[]> rows=new TreeMap<>();
    private final Set<RecordListener> listeners = new LinkedHashSet<>();
    public synchronized void addRecordListener(RecordListener listener) {
        listeners.add(listener);
    }
    private int next=1, references;
    private static File root(){
        File dir=new File(JmeRuntime.current.directory,"rms");
        dir.mkdirs();
        return dir;
    }
    private static File path(String name){
        if(name.isEmpty()||name.length()>32)throw new IllegalArgumentException(name);
        return new File(root(),Base64.getUrlEncoder().encodeToString(name.getBytes(StandardCharsets.UTF_8))+".rms");
    }
    private RecordStore(File file,boolean create)throws RecordStoreException{
        path=file;
        if(!file.exists()){
            if(!create)throw new RecordStoreNotFoundException(file.getName());
            commit();return;
        }
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
            next=in.readInt();
            int count=in.readInt();
            for(int i=0;i<count;i++){
                int id=in.readInt(),size=in.readInt();
                if(size<0||size>file.length())throw new IOException("Invalid record length");
                byte[] data=new byte[size];in.readFully(data);rows.put(id,data);
            }
        }catch(IOException e){throw new RecordStoreException(e.toString());}
    }
    private void commit()throws RecordStoreException{
        File tmp=new File(path+".tmp");
        try{
            try(FileOutputStream raw=new FileOutputStream(tmp);
                DataOutputStream out=new DataOutputStream(new BufferedOutputStream(raw))){
                out.writeInt(next);out.writeInt(rows.size());
                for(Map.Entry<Integer,byte[]> row:rows.entrySet()){
                    out.writeInt(row.getKey());out.writeInt(row.getValue().length);out.write(row.getValue());
                }
                out.flush();raw.getFD().sync();
            }
            Files.move(tmp.toPath(),path.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }catch(IOException e){tmp.delete();throw new RecordStoreFullException(e.toString());}
    }
    public static synchronized RecordStore openRecordStore(String name,boolean create)throws RecordStoreException{
        File f=path(name);RecordStore store=open.get(f);
        if(store==null){store=new RecordStore(f,create);open.put(f,store);}
        store.references++;return store;
    }
    public static synchronized void deleteRecordStore(String name)throws RecordStoreException{
        File f=path(name);
        if(open.containsKey(f))throw new RecordStoreException("Still open");
        if(!f.exists())throw new RecordStoreNotFoundException(name);
        if(!f.delete())throw new RecordStoreException(name);
    }
    public static String[] listRecordStores(){
        String[] files=root().list((dir,name)->name.endsWith(".rms"));
        if(files==null||files.length==0)return null;
        for(int i=0;i<files.length;i++)files[i]=new String(Base64.getUrlDecoder().decode(
            files[i].substring(0,files[i].length()-4)),StandardCharsets.UTF_8);
        Arrays.sort(files);return files;
    }
    public synchronized void closeRecordStore()throws RecordStoreException{
        synchronized(RecordStore.class){check();if(--references==0)open.remove(path);}
    }
    private void check()throws RecordStoreException{
        if(references==0)throw new RecordStoreNotOpenException();
    }
    public synchronized int getNumRecords()throws RecordStoreException{check();return rows.size();}
    public int getSizeAvailable(){return (int)Math.min(Integer.MAX_VALUE,path.getParentFile().getUsableSpace());}
    public synchronized byte[] getRecord(int id)throws RecordStoreException{
        check();byte[] value=rows.get(id);
        if(value==null)throw new InvalidRecordIDException("Missing record "+id);
        return value.length==0?null:value.clone();
    }
    private static byte[] copy(byte[] data,int offset,int size){
        byte[] value=new byte[size];
        if(size!=0)System.arraycopy(data,offset,value,0,size);
        return value;
    }
    public synchronized int addRecord(byte[] b,int offset,int size)throws RecordStoreException{
        check();rows.put(next,copy(b,offset,size));next++;
        try{commit();}catch(RecordStoreException e){rows.remove(--next);throw e;}
        int id = next - 1;
        for (RecordListener listener : new ArrayList<>(listeners)) listener.recordAdded(this, id);
        return id;
    }
    public synchronized void setRecord(int id,byte[] b,int offset,int size)throws RecordStoreException{
        update(id,copy(b,offset,size));
    }
    public synchronized void deleteRecord(int id)throws RecordStoreException{update(id,null);}
    private void update(int id,byte[] data)throws RecordStoreException{
        check();byte[] old=rows.get(id);
        if(old==null)throw new InvalidRecordIDException("Missing record "+id);
        if(data==null)rows.remove(id);else rows.put(id,data);
        try{commit();}catch(RecordStoreException e){rows.put(id,old);throw e;}
        for (RecordListener listener : new ArrayList<>(listeners)) {
            if (data == null) listener.recordDeleted(this, id);
            else listener.recordChanged(this, id);
        }
    }
    public synchronized RecordEnumeration enumerateRecords(RecordFilter filter,RecordComparator comparator,boolean live)throws RecordStoreException{
        check();
        ArrayList<Integer> ids=new ArrayList<>();
        for(int id:rows.keySet())if(filter==null||filter.matches(rows.get(id).clone()))ids.add(id);
        if(comparator!=null)ids.sort((a,b)->comparator.compare(rows.get(a),rows.get(b)));
        return new RecordEnumeration(){
            int index;
            public int nextRecordId()throws RecordStoreException{
                if(index>=ids.size())throw new RecordStoreException("End of enumeration");
                return ids.get(index++);
            }
            public void destroy(){ids.clear();}
        };
    }
}
