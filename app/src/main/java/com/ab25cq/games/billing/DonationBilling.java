package com.ab25cq.games.billing;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.widget.Toast;
import com.android.billingclient.api.*;
import java.util.Collections;
import java.util.List;

/** Google Play is the ownership authority. Purchases are acknowledged, never consumed. */
public final class DonationBilling implements PurchasesUpdatedListener {
    private final Activity activity;
    private final BillingClient client;
    private final Runnable changed;
    private boolean owned,pending,busy,connecting,querying,acknowledging,purchaseFlow,wantsBuy,closed;
    private AlertDialog offerDialog;
    private int purchaseRevision;
    public DonationBilling(Activity activity,Runnable changed) {
        this.activity=activity;this.changed=changed;
        owned=activity.getSharedPreferences("donato",Context.MODE_PRIVATE).getBoolean("owned",false);
        client=BillingClient.newBuilder(activity.getApplicationContext()).setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection().build();
    }
    public String label() {
        if(owned)return "donato\nAlready supported. Thank you!";
        if(pending)return "donato\nPayment pending";
        if(busy)return "donato\nChecking purchase";
        return "donato\nJPY 300 / one-time";
    }
    public void refresh() {
        // Returning from Play must also recover a result whose callback was interrupted.
        if(purchaseFlow) { purchaseFlow=false;busy=false;wantsBuy=false; }
        if(!busy)connect();
    }
    public void buy() {
        if(!alive())return;
        if(busy||purchaseFlow) { message("Checking your purchase. Please wait.");return; }
        if(pending) { message("Your payment is pending. Please complete it in Google Play.");return; }
        if(owned) { message("You have already supported us. Thank you!");return; }
        wantsBuy=true;busy=true;changed.run();connect();
    }
    private boolean alive() { return !closed&&!activity.isFinishing()&&!activity.isDestroyed(); }
    private void ui(Runnable work) { activity.runOnUiThread(()->{ if(alive())work.run(); }); }
    private void connect() {
        if(!alive()||connecting||purchaseFlow)return;
        if(client.isReady()) { query();return; }
        connecting=true;
        client.startConnection(new BillingClientStateListener() {
            @Override public void onBillingSetupFinished(BillingResult result) {
                ui(()->{ connecting=false;if(result.getResponseCode()==BillingClient.BillingResponseCode.OK)query();else unavailable(); });
            }
            @Override public void onBillingServiceDisconnected() { ui(()->{ connecting=false;if(!purchaseFlow)unavailable(); }); }
        });
    }
    private void query() {
        if(querying||acknowledging||purchaseFlow||offerDialog!=null)return;
        querying=true;final int revision=purchaseRevision;
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),(result,purchases)->ui(()->{
            querying=false;
            if(revision!=purchaseRevision) { if(!acknowledging)query();return; }
            if(result.getResponseCode()!=BillingClient.BillingResponseCode.OK) { unavailable();return; }
            if(process(purchases,true))return;
            if(wantsBuy)product();else finish();
        }));
    }
    private boolean process(List<Purchase> purchases,boolean authoritative) {
        Purchase purchased=null;boolean waiting=false;
        if(purchases!=null)for(Purchase p:purchases) {
            DonationProduct.Decision decision=DonationProduct.review(p.getProducts(),p.getPackageName(),
                p.getPurchaseState()==Purchase.PurchaseState.PURCHASED,p.getPurchaseState()==Purchase.PurchaseState.PENDING,p.isAcknowledged());
            if(decision==DonationProduct.Decision.ACKNOWLEDGE||decision==DonationProduct.Decision.OWNED)purchased=p;
            else if(decision==DonationProduct.Decision.PENDING)waiting=true;
        }
        if(purchased!=null) { pending=false;acknowledge(purchased);return true; }
        if(authoritative||waiting) {
            setOwned(false);pending=waiting;changed.run();
        }
        if(waiting) { finish();message("Your payment is pending. Your purchase will update after payment completes.");return true; }
        return false;
    }
    private void acknowledge(Purchase purchase) {
        // Only PURCHASED reaches this method. A pending payment is never acknowledged.
        setOwned(true);changed.run();
        if(purchase.isAcknowledged()) { complete();return; }
        if(acknowledging)return;
        acknowledging=true;busy=true;
        client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.getPurchaseToken()).build(),result->ui(()->{
            acknowledging=false;
            if(result.getResponseCode()==BillingClient.BillingResponseCode.OK)complete();
            else { finish();message("Could not confirm your purchase. Check your connection and reopen the app."); }
        }));
    }
    private void complete() { boolean thank=wantsBuy||purchaseFlow;purchaseFlow=false;finish();if(thank)message("Thank you for supporting development!"); }
    private void product() {
        QueryProductDetailsParams.Product wanted=QueryProductDetailsParams.Product.newBuilder().setProductId(DonationProduct.ID).setProductType(BillingClient.ProductType.INAPP).build();
        client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(Collections.singletonList(wanted)).build(),(result,details)->ui(()->{
            if(result.getResponseCode()!=BillingClient.BillingResponseCode.OK) { unavailable();return; }
            ProductDetails selected=null;ProductDetails.OneTimePurchaseOfferDetails offer=null;
            for(ProductDetails p:details.getProductDetailsList())if(DonationProduct.ID.equals(p.getProductId())&&BillingClient.ProductType.INAPP.equals(p.getProductType())) {
                List<ProductDetails.OneTimePurchaseOfferDetails> offers=p.getOneTimePurchaseOfferDetailsList();
                if(offers!=null)for(ProductDetails.OneTimePurchaseOfferDetails o:offers)
                    if(o.getRentalDetails()==null&&o.getPreorderDetails()==null&&DonationProduct.validPrice(o.getPriceCurrencyCode(),o.getPriceAmountMicros())) { selected=p;offer=o;break; }
            }
            if(selected==null||offer==null) { finish();message("This support purchase is currently unavailable. Please try again later.");return; }
            confirm(selected,offer);
        }));
    }
    private void confirm(ProductDetails details,ProductDetails.OneTimePurchaseOfferDetails offer) {
        offerDialog=new AlertDialog.Builder(activity).setTitle(DonationProduct.NAME)
            .setMessage("Support development with a one-time purchase. There are no recurring charges.\nYour games remain the same.\n\nPrice: "+offer.getFormattedPrice())
            .setNegativeButton("Cancel",(dialog,which)->finish())
            .setPositiveButton("Buy with Google Play",(dialog,which)->{
                purchaseFlow=true;wantsBuy=false;
                BillingFlowParams.ProductDetailsParams item=BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).setOfferToken(offer.getOfferToken()).build();
                BillingResult launched=client.launchBillingFlow(activity,BillingFlowParams.newBuilder().setProductDetailsParamsList(Collections.singletonList(item)).build());
                if(launched.getResponseCode()!=BillingClient.BillingResponseCode.OK) {
                    purchaseFlow=false;finish();
                    if(launched.getResponseCode()==BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED)query();else message("Could not open checkout. Check your Google Play connection.");
                }
            }).create();
        offerDialog.setOnDismissListener(dialog->{ offerDialog=null;if(!purchaseFlow)finish(); });offerDialog.show();
    }
    @Override public void onPurchasesUpdated(BillingResult result,List<Purchase> purchases) {
        ui(()->{
            purchaseRevision++;purchaseFlow=false;
            if(result.getResponseCode()==BillingClient.BillingResponseCode.OK) {
                wantsBuy=true;
                if(!process(purchases,false)) { wantsBuy=false;finish();query(); }
            } else if(result.getResponseCode()==BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) { finish();query(); }
            else { finish();if(result.getResponseCode()!=BillingClient.BillingResponseCode.USER_CANCELED)message("Could not complete the purchase. Check your connection and Google Play."); }
        });
    }
    private void setOwned(boolean value) {
        owned=value;activity.getSharedPreferences("donato",Context.MODE_PRIVATE).edit().putBoolean("owned",value).apply();
    }
    private void unavailable() { boolean asked=wantsBuy;finish();if(asked)message("Could not connect to Google Play. Please use the app installed from Google Play."); }
    private void finish() { busy=false;wantsBuy=false;changed.run(); }
    private void message(String text) { if(alive())Toast.makeText(activity,text,Toast.LENGTH_LONG).show(); }
    public void close() { closed=true;if(offerDialog!=null)offerDialog.dismiss();client.endConnection(); }
}
