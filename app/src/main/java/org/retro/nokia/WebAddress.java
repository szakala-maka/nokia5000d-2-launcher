package org.retro.nokia;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

final class WebAddress {
    private WebAddress() {}

    static String normalize(String input) {
        if (input==null) return null;
        String s=input.trim();
        if (s.isEmpty() || s.indexOf('\\')>=0) return null;
        if (!s.contains("://")) s="https://"+s;
        try {
            URI uri=URI.create(s);
            String scheme=uri.getScheme();
            if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) return null;
            if (uri.getHost()==null || uri.getRawUserInfo()!=null || uri.getPort()>65535) return null;
            return ("http".equalsIgnoreCase(scheme)?"http":"https")+uri.toASCIIString().substring(scheme.length());
        } catch (IllegalArgumentException badUrl) { return null; }
    }

    static String search(int engine,String query) {
        if (query.trim().isEmpty()) return null;
        try {
            String term=URLEncoder.encode(query.trim(),StandardCharsets.UTF_8.name());
            return switch (engine) {
                case 1 -> "https://en.wikipedia.org/wiki/Special:Search?search="+term;
                case 2 -> "https://www.dictionary.com/browse/"+term.replace("+","%20");
                default -> "https://www.google.com/search?q="+term;
            };
        } catch (java.io.UnsupportedEncodingException impossible) { throw new AssertionError(impossible); }
    }
}
