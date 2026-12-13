package org.retro.nokia.jme.wma;

public interface TextMessage extends Message {
    String getAddress();
    void setAddress(String address);
    String getPayloadText();
    void setPayloadText(String text);
}
