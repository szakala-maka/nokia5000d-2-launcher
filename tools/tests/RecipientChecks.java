package org.retro.nokia;

/** Offline checks for the 03.50 recipient data and the single-address boundary. */
public final class RecipientChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    private static boolean matches(String name,String typed) {
        HistoryQuery<String> prefix=SmsRecipient.prefix(typed);
        return prefix!=null && prefix.prefix("",name);
    }
    public static void main(String[] args) {
        check(matches("Ad Tggm","Ad"));
        check(matches("Ad Tggm","a"));
        check(!matches("Ad Tggm","T"));
        check(!matches("Mat Ad","Ad"));
        check(matches("Mat Ad","ma"));
        check(!matches("555","555"));
        check(!matches("Mat Ad",""));
        check(SmsRecipient.label("Ad Tggm","555").equals("Ad Tggm [555];"));
        check(SmsRecipient.label("555","555").equals("555;"));
        check(SmsRecipient.label("","555").equals("555;"));
        SmsRecipient person=new SmsRecipient("Mat Ad");
        for (String value:new String[]{"5550","5551","55-51","*12#","5550;5551","BANK5","555,44",""})
            person.add(value,"normal","primary");
        check(person.numbers.size()==2);
        check(person.numbers.get(0).value().equals("5550"));
        check(person.numbers.get(1).value().equals("5551"));
        check(!Comms.smsNumber(SmsRecipient.label("Mat Ad","5551")));
        check(!Comms.smsNumber("Ad"));
        check(!Comms.smsNumber("555;"));
        check(Comms.smsNumber("+15550101"));
        System.out.println("Recipient prefix, label, deduplication and SMS destination checks passed");
    }
}
