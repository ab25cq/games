package com.ab25cq.games.billing;

import java.util.Arrays;
import java.util.Collections;

public final class DonationProductTest {
    static void check(boolean ok,String message) { if(!ok)throw new AssertionError(message); }
    public static void main(String[] args) {
        String app="com.ab25cq.games";
        check(DonationProduct.ID.equals("donato_300"),"stable Play product id");
        check(DonationProduct.matches(Collections.singletonList("donato_300"),app),"correct item and app");
        check(!DonationProduct.matches(Collections.singletonList("donato_300"),"com.other.app"),"reject different app");
        check(!DonationProduct.matches(Collections.singletonList("donato_3000"),app),"reject similar product id");
        check(!DonationProduct.matches(null,app)&&!DonationProduct.matches(Collections.emptyList(),app),"reject absent product");
        check(DonationProduct.matches(Arrays.asList("another","donato_300"),app),"find product in purchase list");
        check(DonationProduct.validPrice("JPY",300_000_000L),"exact 300 JPY in micros");
        check(!DonationProduct.validPrice("JPY",300L)&&!DonationProduct.validPrice("JPY",3_000_000_000L),"reject unit error and 3000 JPY");
        check(!DonationProduct.validPrice("USD",300_000_000L)&&!DonationProduct.validPrice(null,300_000_000L),"reject wrong currency");
        check(DonationProduct.review(Arrays.asList("donato_300"),app,false,true,false)==DonationProduct.Decision.PENDING,"pending payment never acknowledged");
        check(DonationProduct.review(Arrays.asList("donato_300"),app,true,false,false)==DonationProduct.Decision.ACKNOWLEDGE,"new completed purchase needs acknowledgment");
        check(DonationProduct.review(Arrays.asList("donato_300"),app,true,false,true)==DonationProduct.Decision.OWNED,"restored acknowledged item remains owned");
        check(DonationProduct.review(Arrays.asList("wrong"),app,true,false,false)==DonationProduct.Decision.IGNORE,"do not acknowledge other products");
        check(DonationProduct.review(Arrays.asList("donato_300"),app,false,false,true)==DonationProduct.Decision.IGNORE,"acknowledged flag alone never grants ownership");
        System.out.println("PASS: donation identity, exact price, pending/completed/restored purchase policy");
    }
}
