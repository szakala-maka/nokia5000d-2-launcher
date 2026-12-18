package org.retro.nokia;

import java.util.List;
import static org.retro.nokia.SuiteStore.*;

/** Run with org.json and assertions enabled. No Android device required. */
public final class SuiteStoreChecks {
    private static void rejected(Runnable operation) {
        try { operation.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Invalid change accepted");
    }

    public static void main(String[] args) {
        SuiteStore s=new SuiteStore("");
        List<Item> root=s.children(ROOT,"",0,false);
        assert root.size()==3 && root.get(2).name.equals(ANDROID);
        assert s.sizeLabel(root.get(0),false).equals("685 kB");
        assert s.sizeLabel(root.get(1),true).equals("675 kB");
        assert s.children(COLLECTION,"",3,true).get(1).name.equals("Download!");
        assert s.children(COLLECTION,"co",0,false).size()==1;
        rejected(()->s.remove(root));
        rejected(()->s.folder(ROOT,"games",1));
        Item folder=s.folder(ROOT,"Test",10), child=s.folder(folder.id,"Sub",20);
        rejected(()->s.transfer(List.of(folder),child.id,true));
        Item snake=s.children(GAMES,"sn",0,false).get(0);
        s.transfer(List.of(snake),child.id,true);
        rejected(()->s.transfer(List.of(snake),child.id,false));
        s.rename(folder,"Archive");
        assert s.path(child.id).equals("Archive/Sub");
        s.transfer(List.of(folder),COLLECTION,true);
        s.remove(List.of(folder,snake));
        assert s.missing().isEmpty();
        SuiteStore loaded=new SuiteStore(s.encode());
        Item copy=loaded.children(COLLECTION,"Arch",0,false).get(0);
        assert loaded.sizeLabel(copy,false).equals("244 kB");
        loaded.transfer(List.of(copy),ROOT,false);
        assert loaded.children(ROOT,"arch",0,false).get(0)==copy;
        loaded.remove(List.of(copy));
        assert loaded.missing().equals(List.of("Snake III"));
        loaded.restore("Snake III");
        assert loaded.children(GAMES,"",0,false).get(3).signed();
        assert new SuiteStore(loaded.encode()).missing().isEmpty();
        rejected(()->new SuiteStore("[[\"x\",\"x\",\"Cycle\",true,1]]"));
        System.out.println("Application folder checks passed");
    }
}
