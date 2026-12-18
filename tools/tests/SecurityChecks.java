package org.retro.nokia;

/** Run with the compiled SecuritySettings classes and a JDK with standard trust roots. */
public final class SecurityChecks {
    public static void main(String[] args) throws Exception {
        var roots=SecuritySettings.Authority.read();
        if (roots.isEmpty()) throw new AssertionError("Expected the JDK's public trust anchors");
        String previous="";
        for (var root:roots) {
            if (root.name.isEmpty() || previous.compareToIgnoreCase(root.name)>0)
                throw new AssertionError("Missing or unsorted authority name");
            previous=root.name;
            String details=root.details();
            if (!details.matches("(?s)Issuer:\n.+\nOwner:\n.+\nValid from:\n\\d{2}-\\d{2}-\\d{4}"
                    +"\nValid until:\n\\d{2}-\\d{2}-\\d{4}\nSerial number:\n-?[0-9A-F]+"
                    +"\nSHA-256:\n[0-9A-F]{2}( [0-9A-F]{2}){31}"))
                throw new AssertionError("Incomplete authority details");
        }
        System.out.println("Checked "+roots.size()+" public authorities");
    }
}
