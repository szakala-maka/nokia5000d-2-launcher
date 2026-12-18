package org.retro.nokia;

import java.util.ArrayList;
import java.util.List;

/** A phonebook entry is one choice even when it has several phone numbers. */
final class SmsRecipient {
    record Number(String value,String icon,String primaryIcon) {}
    final String name;
    final List<Number> numbers=new ArrayList<>();

    SmsRecipient(String name) { this.name=name; }

    void add(String raw,String icon,String primaryIcon) {
        String number=CommsDial.normalize(raw);
        if (!Comms.smsNumber(number)) return;
        for (Number n:numbers) if (n.value.equals(number)) return;
        numbers.add(new Number(number,icon,primaryIcon));
    }

    static String label(String name,String number) {
        return name.isEmpty() || number.equals(CommsDial.normalize(name)) ?
                number+";" : name+" ["+number+"];";
    }

    static HistoryQuery<String> prefix(String query) {
        return query.isEmpty() || Comms.smsNumber(query)?null:new HistoryQuery<>(0,query);
    }
}
