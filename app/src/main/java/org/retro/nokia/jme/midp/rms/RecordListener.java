package org.retro.nokia.jme.midp.rms;

public interface RecordListener {
    void recordAdded(RecordStore store, int id);
    void recordChanged(RecordStore store, int id);
    void recordDeleted(RecordStore store, int id);
}
