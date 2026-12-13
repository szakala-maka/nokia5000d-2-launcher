package org.retro.nokia.jme.midp.media;
public interface Player {
    void addPlayerListener(PlayerListener listener); void removePlayerListener(PlayerListener listener);
    void close(); void deallocate(); String getContentType(); Control getControl(String type);
    long getDuration(); long getMediaTime(); int getState(); void prefetch() throws MediaException;
    void realize() throws MediaException; void setLoopCount(int count); long setMediaTime(long time);
    void start() throws MediaException; void stop();
}
