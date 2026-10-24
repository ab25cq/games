package com.ab25cq.games.billing;

import java.util.List;

/** The permanent, non-consumable developer-support product. */
public final class DonationProduct {
    public static final String ID="donato_300";
    public static final String NAME="Developer support (JPY 300, one-time)";
    public static final String PACKAGE="com.ab25cq.games";
    public static final long PRICE_MICROS=300_000_000L;
    public enum Decision { IGNORE,PENDING,ACKNOWLEDGE,OWNED }
    private DonationProduct() { }
    public static Decision review(List<String> ids,String packageName,boolean purchased,boolean pending,boolean acknowledged) {
        if(!matches(ids,packageName))return Decision.IGNORE;
        if(purchased)return acknowledged?Decision.OWNED:Decision.ACKNOWLEDGE;
        return pending?Decision.PENDING:Decision.IGNORE;
    }
    public static boolean matches(List<String> ids,String packageName) {
        return PACKAGE.equals(packageName)&&ids!=null&&ids.contains(ID);
    }
    public static boolean validPrice(String currency,long micros) {
        return "JPY".equals(currency)&&micros==PRICE_MICROS;
    }
}
