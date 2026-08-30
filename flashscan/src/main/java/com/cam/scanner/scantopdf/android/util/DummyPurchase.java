package com.cam.scanner.scantopdf.android.util;

import com.cam.scanner.scantopdf.android.rest.model.DummyPurchaseModel;

public class DummyPurchase {

    public DummyPurchaseModel getDummyPurchasePremium() {

        String orderId = "AC.5678-2923-6539-12348";

        String packageName =
                "com.utilify.boost.cleaner";

        /*
         * New Google Play subscription product:
         *
         * premium_subscription
         */
        String productId_SKU =
                Constants.PRODUCT_ID_PREMIUM;

        Long purchaseTime =
                System.currentTimeMillis();

        /*
         * Purchase.PurchaseState.PURCHASED = 1
         *
         * Your previous dummy value was 0, which represents
         * UNSPECIFIED.
         */
        int purchaseState = 1;

        String purchaseToken =
                "ACprehohilhlomopbjpcpdd.AO-J1Ox7GVMdNAvxF46ifeaq26GVPlo_n6rvjEYLVunc3_OInZgtZnswZB0yqumN0NfxK2Y-uVMKJqSATGQJf54qaGrcOPaKJLi-4TsqKQYYzjYkRsq9TjiSrWpqcM4vnOlQjSk6xUTSiLIYjdpIv0QNcx2wPREITL";

        boolean isAutoRenewing = true;

        boolean isAcknowledged = false;


        DummyPurchaseModel dummyPurchaseModel =
                new DummyPurchaseModel();

        dummyPurchaseModel.setOrderId(
                orderId
        );

        dummyPurchaseModel.setPackageName(
                packageName
        );

        dummyPurchaseModel.setProductId(
                productId_SKU
        );

        dummyPurchaseModel.setPurchaseTime(
                purchaseTime
        );

        dummyPurchaseModel.setPurchaseState(
                purchaseState
        );

        dummyPurchaseModel.setPurchaseToken(
                purchaseToken
        );

        dummyPurchaseModel.setAutoRenewing(
                isAutoRenewing
        );

        dummyPurchaseModel.setAcknowledged(
                isAcknowledged
        );

        return dummyPurchaseModel;
    }
}