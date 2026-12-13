package org.retro.nokia.jme;

import org.retro.nokia.jme.midp.io.Connection;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Linkage for Snake III 1.5 on a handset without JSR-82. No Android Bluetooth
 * permission or radio use. Discovery fails before a connection can be made.
 */
public final class OfflineBluetooth {
    private OfflineBluetooth() {}
    public static final class BluetoothStateException extends IOException {}
    public static final class ServiceRegistrationException extends IOException {}
    public interface DiscoveryListener {}
    public interface L2CAPConnection extends Connection {
        int getReceiveMTU();
        boolean ready();
        int receive(byte[] b);
        void send(byte[] b);
    }
    public interface L2CAPConnectionNotifier extends Connection {
        L2CAPConnection acceptAndOpen();
    }
    public interface ServiceRecord {
        DataElement getAttributeValue(int attr);
        String getConnectionURL(int security,boolean master);
        boolean setAttributeValue(int attr,DataElement value);
    }
    public static class RemoteDevice {}
    public abstract static class DeviceClass { public abstract int getMajorDeviceClass(); }
    public abstract static class DiscoveryAgent {
        public abstract boolean cancelInquiry(DiscoveryListener listener);
        public abstract boolean cancelServiceSearch(int id);
        public abstract int searchServices(int[] attrs,UUID[] ids,RemoteDevice device,DiscoveryListener listener);
        public abstract boolean startInquiry(int code,DiscoveryListener listener);
    }
    public abstract static class LocalDevice {
        public static LocalDevice getLocalDevice() throws BluetoothStateException {
            throw new BluetoothStateException();
        }
        public static String getProperty(String name) { return null; }
        public abstract int getDiscoverable();
        public abstract DiscoveryAgent getDiscoveryAgent();
        public abstract ServiceRecord getRecord(Connection c);
        public abstract boolean setDiscoverable(int mode);
        public abstract void updateRecord(ServiceRecord record);
    }
    public static final class UUID {
        private final String hex;
        public UUID(String hex,boolean shortId) { this.hex=hex; }
        public String toString() { return hex; }
    }
    public static final class DataElement {
        private final int type;
        private final Object value;
        private final ArrayList<DataElement> children=new ArrayList<>();
        public DataElement(int type,Object value) { this.type=type; this.value=value; }
        public DataElement(int type) { this(type,null); }
        public DataElement(int type,long value) { this(type,Long.valueOf(value)); }
        public DataElement(boolean value) { this(40,Boolean.valueOf(value)); }
        public int getDataType() { return type; }
        public void addElement(DataElement item) { children.add(item); }
        public Object getValue() { return value==null?java.util.Collections.enumeration(children):value; }
        public long getLong() { return (Long)value; }
    }
}
