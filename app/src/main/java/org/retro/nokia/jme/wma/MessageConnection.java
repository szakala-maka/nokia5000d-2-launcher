package org.retro.nokia.jme.wma;

import org.retro.nokia.jme.midp.io.Connection;

public interface MessageConnection extends Connection {
    Message newMessage(String type);
    void send(Message message);
    Message receive();
    void setMessageListener(MessageListener listener);
    void close();
}
