package org.retro.nokia.jme.midp.io;

public final class Connector {
    public static Connection open(String url) {
        // Backgammon catches permission denial and switches off remote matches.
        throw new SecurityException("Offline games only");
    }
}
