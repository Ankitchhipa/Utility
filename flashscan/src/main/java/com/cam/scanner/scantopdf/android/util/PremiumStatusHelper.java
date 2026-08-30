package com.cam.scanner.scantopdf.android.util;

import android.content.Context;

import com.android.billingclient.api.Purchase;

import java.util.List;

public final class PremiumStatusHelper {

    private PremiumStatusHelper() {
    }

    public static PremiumState applySubscriptionPurchases(
            PrefManager prefManager,
            List<Purchase> purchases
    ) {

        PremiumState state =
                getPremiumState(purchases);

        prefManager.setPremiumYearly(
                state.isYearlyPremium()
        );

        prefManager.setPremiumMonthly(
                state.isMonthlyPremium()
        );

        return state;
    }

    public static PremiumState getPremiumState(
            List<Purchase> purchases
    ) {

        boolean premiumFound = false;

        if (purchases != null && !purchases.isEmpty()) {

            for (Purchase purchase : purchases) {

                if (purchase.getPurchaseState()
                        != Purchase.PurchaseState.PURCHASED) {
                    continue;
                }

                List<String> products =
                        purchase.getProducts();

                /*
                 * New Google Play subscription:
                 *
                 * premium_subscription
                 *
                 * Both monthly and yearly use this
                 * same Product ID.
                 */
                if (products.contains(
                        Constants.PRODUCT_ID_PREMIUM
                )) {

                    premiumFound = true;

                    break;
                }
            }
        }

        /*
         * We only know that the user has an active
         * premium_subscription.
         *
         * We cannot distinguish monthly/yearly here
         * from Purchase.getProducts().
         */
        return new PremiumState(
                premiumFound,
                premiumFound
        );
    }

    public static void syncPremiumTopic(Context context, PrefManager prefManager) {
        SubscribeToTopic subscribeToTopic = new SubscribeToTopic(context);
        if (prefManager.isPremium()) {
            subscribeToTopic.doUnsubscribeFromTopic(Constants.SubscribeToTopic.FREE);
            subscribeToTopic.doSubscribeToTopic(Constants.SubscribeToTopic.BOTH_PREMIUM);
            prefManager.setUnsubscribeFromFree(true);
        } else {
            prefManager.setUnsubscribeFromFree(false);
        }
    }

    public static final class PremiumState {
        private final boolean yearlyPremium;
        private final boolean monthlyPremium;

        private PremiumState(boolean yearlyPremium, boolean monthlyPremium) {
            this.yearlyPremium = yearlyPremium;
            this.monthlyPremium = monthlyPremium;
        }

        public boolean isYearlyPremium() {
            return yearlyPremium;
        }

        public boolean isMonthlyPremium() {
            return monthlyPremium;
        }

        public boolean isPremium() {
            return yearlyPremium || monthlyPremium;
        }
    }
}
