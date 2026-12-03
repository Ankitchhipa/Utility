package com.cam.scanner.scantopdf.android.activities;

import android.content.Context;
import android.content.Intent;
import android.content.res.TypedArray;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.AcknowledgePurchaseResponseListener;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;

import com.cam.scanner.scantopdf.android.AppController;
import com.cam.scanner.scantopdf.android.R;
import com.cam.scanner.scantopdf.android.adapters.DescriptionAdapter;
import com.cam.scanner.scantopdf.android.adapters.FeatureAdapter;
import com.cam.scanner.scantopdf.android.db.DBHandler;
import com.cam.scanner.scantopdf.android.models.DescriptionModel;
import com.cam.scanner.scantopdf.android.models.FeatureModel;
import com.cam.scanner.scantopdf.android.rest.OrderToApi;
import com.cam.scanner.scantopdf.android.rest.callbacks.OnApiResult;
import com.cam.scanner.scantopdf.android.rest.model.DummyPurchaseModel;
import com.cam.scanner.scantopdf.android.util.Constants;
import com.cam.scanner.scantopdf.android.util.DummyPurchase;
import com.cam.scanner.scantopdf.android.util.FlashScanUtil;
import com.cam.scanner.scantopdf.android.util.PrefManager;
import com.cam.scanner.scantopdf.android.util.SubscribeToTopic;

import java.util.ArrayList;
import java.util.List;

public class PremiumActivity extends AppCompatActivity
        implements View.OnClickListener,
        PurchasesUpdatedListener,
        AcknowledgePurchaseResponseListener {

    private static final String TAG =
            PremiumActivity.class.getSimpleName();

    private BillingClient billingClient;

    private View incPb;

    /*
     * Only ONE ProductDetails now.
     *
     * Google Play:
     *
     * premium_subscription
     *      ├── monthly
     *      │      └── trial-3days
     *      │
     *      └── yearly
     */
    private ProductDetails finalProductDetails;

    /*
     * Subscription offers/base plans.
     */
    private ProductDetails.SubscriptionOfferDetails monthlyOffer;
    private ProductDetails.SubscriptionOfferDetails yearlyOffer;
    private ProductDetails.SubscriptionOfferDetails trialOffer;

    private PrefManager prefManager;

    /*
     * One subscription product means one restore state.
     */
    private boolean restoreFound;

    private FlashScanUtil util;
    private Context context;

    private Button btBuyNow;
    private Button btBuyNowMonthly;

    private FrameLayout flNoInternet;
    private RelativeLayout flActivityPremium;

    private ProgressBar pbPice;
    private ProgressBar pbPiceMonthly;

    private List<FeatureModel> featureModelList;
    private FeatureAdapter featureAdapter;

    private List<DescriptionModel> descriptionModelList;
    private DescriptionAdapter descriptionAdapter;

    private RecyclerView featureRecycler;
    private RecyclerView descriptionRecycler;

    private ImageView ivClose;
    private ImageView ivCloseNoInternet;

    private DBHandler dbHandler;

    private Purchase finalPurchase;

    private long lastClickedTime = 0;

    private TextView tv_getAccess;

    private int whichRestore;
    private int whichBuyNow;


    // ---------------------------------------------------------
    // Main thread helper
    // ---------------------------------------------------------

    private void runOnMainThread(Runnable action) {

        if (Looper.myLooper() == Looper.getMainLooper()) {

            action.run();

        } else {

            runOnUiThread(action);
        }
    }


    // ---------------------------------------------------------
    // onCreate
    // ---------------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(
                R.layout.activity_premium_netcheck
        );

        findIds();

        initObjects();

        if (util.isConnectingToInternet()) {

            flActivityPremium.setVisibility(View.VISIBLE);
            flNoInternet.setVisibility(View.GONE);

            if (Constants.IS_ORDER_REAL) {

                connectBillingService();

            } else {

                productOnUI();
                productOnUIMonthly();
            }

        } else {

            flActivityPremium.setVisibility(View.GONE);
            flNoInternet.setVisibility(View.VISIBLE);

            View retry = findViewById(R.id.btn_retry_no_internet);
            retry.setVisibility(View.VISIBLE);
            retry.setOnClickListener(v -> {
                if (util.isConnectingToInternet()) {
                    recreate();
                } else {
                    Toast.makeText(this, R.string.no_internet_connection, Toast.LENGTH_SHORT).show();
                }
            });
        }

        setFeatureList();

        setDescriptionList();

        clickListeners();
    }


    // ---------------------------------------------------------
    // Progress
    // ---------------------------------------------------------

    private void loadPriceProgress() {

        runOnMainThread(() -> {

            pbPice.setVisibility(View.VISIBLE);
            pbPiceMonthly.setVisibility(View.VISIBLE);

            btBuyNow.setEnabled(false);
            btBuyNowMonthly.setEnabled(false);
        });
    }


    private void hidePriceProgress() {

        runOnMainThread(() -> {

            pbPice.setVisibility(View.GONE);
            pbPiceMonthly.setVisibility(View.GONE);

            btBuyNow.setEnabled(true);
            btBuyNowMonthly.setEnabled(true);
        });
    }


    // ---------------------------------------------------------
    // Billing connection
    // ---------------------------------------------------------

    private void connectBillingService() {

        loadPriceProgress();

        billingClient = BillingClient.newBuilder(this)

                .enablePendingPurchases(
                        PendingPurchasesParams
                                .newBuilder()
                                .enableOneTimeProducts()
                                .build()
                )

                .setListener(this)

                .build();


        billingClient.startConnection(
                new BillingClientStateListener() {

                    @Override
                    public void onBillingSetupFinished(
                            BillingResult billingResult) {

                        if (billingResult.getResponseCode()
                                == BillingClient.BillingResponseCode.OK) {

                            queryExistingSubscription();

                        } else {

                            Log.e(
                                    TAG,
                                    "Billing setup failed: "
                                            + billingResult.getDebugMessage()
                            );

                            hidePriceProgress();
                        }
                    }


                    @Override
                    public void onBillingServiceDisconnected() {

                        Log.e(
                                TAG,
                                "Billing service disconnected"
                        );

                        hidePriceProgress();
                    }
                }
        );
    }


    // ---------------------------------------------------------
    // Check existing subscription
    // ---------------------------------------------------------

    private void queryExistingSubscription() {

        QueryPurchasesParams params =
                QueryPurchasesParams.newBuilder()

                        .setProductType(
                                BillingClient.ProductType.SUBS
                        )

                        .build();


        billingClient.queryPurchasesAsync(
                params,
                (billingResult, purchases) -> {

                    restoreFound = false;

                    if (billingResult.getResponseCode()
                            == BillingClient.BillingResponseCode.OK
                            && purchases != null) {

                        for (Purchase purchase : purchases) {

                            if (purchase.getPurchaseState()
                                    != Purchase.PurchaseState.PURCHASED) {

                                continue;
                            }


                            List<String> products =
                                    purchase.getProducts();


                            /*
                             * Both monthly and yearly now return:
                             *
                             * premium_subscription
                             */
                            if (products.contains(
                                    Constants.PRODUCT_ID_PREMIUM)) {

                                restoreFound = true;

                                finalPurchase = purchase;

                                break;
                            }
                        }
                    }


                    runOnMainThread(
                            this::getInAppProduct
                    );
                }
        );
    }


    // ---------------------------------------------------------
    // Init
    // ---------------------------------------------------------

    private void initObjects() {

        context = this;

        prefManager = new PrefManager(context);

        util = new FlashScanUtil(context);

        dbHandler =
                AppController.getINSTANCE().dbHandler;
    }


    // ---------------------------------------------------------
    // Click listeners
    // ---------------------------------------------------------

    private void clickListeners() {

        btBuyNow.setOnClickListener(this);

        btBuyNowMonthly.setOnClickListener(this);

        ivClose.setOnClickListener(this);

        ivCloseNoInternet.setOnClickListener(this);
    }


    // ---------------------------------------------------------
    // Find views
    // ---------------------------------------------------------

    private void findIds() {

        btBuyNow =
                findViewById(R.id.btn_buy_now);

        btBuyNowMonthly =
                findViewById(R.id.btn_buy_now_quartely);

        incPb =
                findViewById(R.id.progress_lay);

        flNoInternet =
                findViewById(R.id.fl_no_internet_lay);

        flActivityPremium =
                findViewById(R.id.fl_activity_premium);

        pbPice =
                findViewById(R.id.progress_bar_price);

        pbPiceMonthly =
                findViewById(R.id.progress_bar_price_quartely);

        featureRecycler =
                findViewById(R.id.featureRecycler);

        descriptionRecycler =
                findViewById(R.id.descriptionRecycler);

        tv_getAccess =
                findViewById(R.id.tv_getAccess);

        tv_getAccess.requestFocus();

        ivClose =
                findViewById(R.id.closeIcon);

        ivCloseNoInternet =
                findViewById(R.id.iv_close_no_internet);
    }


    // ---------------------------------------------------------
    // Click
    // ---------------------------------------------------------

    @Override
    public void onClick(View v) {

        int id = v.getId();


        // YEARLY
        if (id == R.id.btn_buy_now) {

            if (SystemClock.elapsedRealtime()
                    - lastClickedTime < 1000) {

                return;
            }

            lastClickedTime =
                    SystemClock.elapsedRealtime();

            whichBuyNow =
                    Constants.BUY_NOW_YEARLY;

            buyNowClicked();
        }


        // MONTHLY
        else if (id == R.id.btn_buy_now_quartely) {

            if (SystemClock.elapsedRealtime()
                    - lastClickedTime < 1000) {

                return;
            }

            lastClickedTime =
                    SystemClock.elapsedRealtime();

            whichBuyNow =
                    Constants.BUY_NOW_MONTHLY;

            buyNowClicked();
        }


        // CLOSE
        else if (id == R.id.closeIcon) {

            finish();
        }


        // CLOSE NO INTERNET
        else if (id == R.id.iv_close_no_internet) {

            finish();
        }
    }


    // ---------------------------------------------------------
    // Buy button clicked
    // ---------------------------------------------------------

    private void buyNowClicked() {

        /*
         * If an existing subscription is found,
         * treat this as restore.
         *
         * IMPORTANT:
         *
         * Because monthly/yearly are now base plans
         * under the same subscription product, Google Play
         * does not return separate product IDs.
         */
        if (restoreFound) {

            restoreExistingSubscription();

        } else {

            makePayment(whichBuyNow);
        }
    }


    // ---------------------------------------------------------
    // Restore existing subscription
    // ---------------------------------------------------------

    private void restoreExistingSubscription() {

        if (finalPurchase == null) {
            return;
        }


        /*
         * We don't know monthly/yearly only from
         * Purchase.getProducts(), because both use:
         *
         * premium_subscription
         *
         * Therefore use the button selected by user.
         */
        if (whichBuyNow == Constants.BUY_NOW_YEARLY) {

            Constants.YEARLY_PLAN_RESTORED = true;

            allDone();

        } else {

            allDoneMonthly();
        }
    }


    // ---------------------------------------------------------
    // Billing payment
    // ---------------------------------------------------------

    private void makePayment(int whichBuyNow) {

        /*
         * Dummy purchase for non-real billing.
         */
        if (!Constants.IS_ORDER_REAL) {

            DummyPurchaseModel dummyPurchaseModel =
                    new DummyPurchase().getDummyPurchasePremium();

            handleDummyPurchase(
                    dummyPurchaseModel,
                    whichBuyNow
            );

            return;
        }


        if (billingClient == null) {

            Toast.makeText(
                    context,
                    getString(
                            R.string.google_play_billing
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }


        if (finalProductDetails == null) {

            Toast.makeText(
                    context,
                    getString(
                            R.string.google_play_billing
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }


        ProductDetails.SubscriptionOfferDetails selectedOffer;


        // -----------------------------------------------------
        // MONTHLY
        // -----------------------------------------------------

        if (whichBuyNow == Constants.BUY_NOW_MONTHLY) {

            /*
             * If 3-day trial offer exists,
             * use trial offer.
             *
             * Otherwise use normal monthly base plan.
             */
            if (trialOffer != null) {

                selectedOffer = trialOffer;

            } else {

                selectedOffer = monthlyOffer;
            }

        }


        // -----------------------------------------------------
        // YEARLY
        // -----------------------------------------------------

        else {

            selectedOffer = yearlyOffer;
        }


        // -----------------------------------------------------
        // Validate offer
        // -----------------------------------------------------

        if (selectedOffer == null) {

            Toast.makeText(
                    context,
                    getString(
                            R.string.google_play_billing
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            Log.e(
                    TAG,
                    "Subscription offer not found. " +
                            "Buy type = " + whichBuyNow
            );

            return;
        }


        // -----------------------------------------------------
        // Save price
        // -----------------------------------------------------

        String price =
                getRecurringPrice(selectedOffer);


        if (whichBuyNow == Constants.BUY_NOW_MONTHLY) {

            prefManager.setMonthlyPlanPrice(price);

        } else {

            prefManager.setYearlyPlanPrice(price);
        }


        // -----------------------------------------------------
        // Billing params
        // -----------------------------------------------------

        List<BillingFlowParams.ProductDetailsParams>
                productDetailsParamsList =
                new ArrayList<>();


        productDetailsParamsList.add(

                BillingFlowParams.ProductDetailsParams
                        .newBuilder()

                        .setProductDetails(
                                finalProductDetails
                        )

                        /*
                         * VERY IMPORTANT:
                         *
                         * Monthly/yearly are selected
                         * through offerToken.
                         */
                        .setOfferToken(
                                selectedOffer.getOfferToken()
                        )

                        .build()
        );


        BillingFlowParams flowParams =
                BillingFlowParams.newBuilder()

                        .setProductDetailsParamsList(
                                productDetailsParamsList
                        )

                        .build();


        billingClient.launchBillingFlow(
                PremiumActivity.this,
                flowParams
        );
    }


    // ---------------------------------------------------------
    // Query subscription product
    // ---------------------------------------------------------

    private void getInAppProduct() {

        loadPriceProgress();


        List<QueryProductDetailsParams.Product>
                productList =
                new ArrayList<>();


        /*
         * ONLY ONE PRODUCT ID.
         *
         * premium_subscription
         */
        productList.add(

                QueryProductDetailsParams.Product
                        .newBuilder()

                        .setProductId(
                                Constants.PRODUCT_ID_PREMIUM
                        )

                        .setProductType(
                                BillingClient.ProductType.SUBS
                        )

                        .build()
        );


        QueryProductDetailsParams params =
                QueryProductDetailsParams.newBuilder()

                        .setProductList(productList)

                        .build();


        billingClient.queryProductDetailsAsync(
                params,
                (billingResult, productDetailsResult) -> {

                    runOnMainThread(() -> {

                        hidePriceProgress();


                        if (billingResult.getResponseCode()
                                != BillingClient.BillingResponseCode.OK) {

                            Log.e(
                                    TAG,
                                    "Product query failed: "
                                            + billingResult.getDebugMessage()
                            );

                            return;
                        }


                        if (productDetailsResult == null
                                || productDetailsResult
                                .getProductDetailsList() == null
                                || productDetailsResult
                                .getProductDetailsList()
                                .isEmpty()) {

                            Log.e(
                                    TAG,
                                    "No subscription product found"
                            );

                            return;
                        }


                        for (ProductDetails productDetails :
                                productDetailsResult
                                        .getProductDetailsList()) {


                            if (Constants.PRODUCT_ID_PREMIUM
                                    .equals(
                                            productDetails
                                                    .getProductId()
                                    )) {


                                finalProductDetails =
                                        productDetails;


                                findSubscriptionPlans(
                                        productDetails
                                );


                                break;
                            }
                        }
                    });
                }
        );
    }


    // ---------------------------------------------------------
    // Find monthly/yearly/trial offers
    // ---------------------------------------------------------

    private void findSubscriptionPlans(
            ProductDetails productDetails) {

        monthlyOffer = null;

        yearlyOffer = null;

        trialOffer = null;


        List<ProductDetails.SubscriptionOfferDetails>
                offers =
                productDetails
                        .getSubscriptionOfferDetails();


        if (offers == null || offers.isEmpty()) {

            Log.e(
                    TAG,
                    "No subscription offers found"
            );

            productOnUI();

            productOnUIMonthly();

            return;
        }


        for (ProductDetails.SubscriptionOfferDetails offer :
                offers) {


            String basePlanId =
                    offer.getBasePlanId();

            String offerId =
                    offer.getOfferId();


            Log.d(
                    TAG,
                    "Subscription offer: " +
                            "basePlan=" + basePlanId +
                            ", offerId=" + offerId
            );


            // -------------------------------------------------
            // MONTHLY
            // -------------------------------------------------

            if (Constants.BASE_PLAN_MONTHLY
                    .equals(basePlanId)) {


                /*
                 * Trial offer:
                 *
                 * basePlanId = monthly
                 * offerId = trial-3days
                 */
                if (Constants.OFFER_TRIAL_3_DAYS
                        .equals(offerId)) {

                    trialOffer = offer;

                } else {

                    /*
                     * Normal monthly base plan.
                     */
                    monthlyOffer = offer;
                }
            }


            // -------------------------------------------------
            // YEARLY
            // -------------------------------------------------

            else if (Constants.BASE_PLAN_YEARLY
                    .equals(basePlanId)) {

                yearlyOffer = offer;
            }
        }


        Log.d(
                TAG,
                "monthlyOffer = " + (monthlyOffer != null)
        );

        Log.d(
                TAG,
                "trialOffer = " + (trialOffer != null)
        );

        Log.d(
                TAG,
                "yearlyOffer = " + (yearlyOffer != null)
        );


        productOnUI();

        productOnUIMonthly();
    }


    // ---------------------------------------------------------
    // Get recurring price
    // ---------------------------------------------------------

    private String getRecurringPrice(
            ProductDetails.SubscriptionOfferDetails offer) {


        if (offer == null) {
            return "";
        }


        if (offer.getPricingPhases() == null) {
            return "";
        }


        List<ProductDetails.PricingPhase> phases =
                offer.getPricingPhases()
                        .getPricingPhaseList();


        if (phases == null || phases.isEmpty()) {
            return "";
        }


        /*
         * Last pricing phase is the recurring price.
         *
         * Example trial:
         *
         * Phase 1 -> Free for 3 days
         * Phase 2 -> ₹499/month
         *
         * We want Phase 2.
         */
        ProductDetails.PricingPhase phase =
                phases.get(phases.size() - 1);


        return phase.getFormattedPrice();
    }


    // ---------------------------------------------------------
    // Monthly UI
    // ---------------------------------------------------------

    private void productOnUIMonthly() {

        String price = "249";


        /*
         * If trial exists, display recurring price
         * from trial offer.
         *
         * Otherwise use normal monthly offer.
         */
        ProductDetails.SubscriptionOfferDetails offer;


        if (trialOffer != null) {

            offer = trialOffer;

        } else {

            offer = monthlyOffer;
        }


        String recurringPrice =
                getRecurringPrice(offer);


        if (!recurringPrice.isEmpty()) {

            price = recurringPrice;
        }


        if (restoreFound) {

            btBuyNowMonthly.setText(
                    getString(
                            R.string.restore_payment
                    )
            );

        } else {

            btBuyNowMonthly.setText(
                    String.format(
                            getString(
                                    R.string.buy_now_for_499_per_month
                            ),
                            price
                    )
            );
        }
    }


    // ---------------------------------------------------------
    // Yearly UI
    // ---------------------------------------------------------

    private void productOnUI() {

        String price = "799";


        String yearlyPrice =
                getRecurringPrice(yearlyOffer);


        if (!yearlyPrice.isEmpty()) {

            price = yearlyPrice;
        }


        if (restoreFound) {

            btBuyNow.setText(
                    getString(
                            R.string.restore_payment
                    )
            );

        } else {

            btBuyNow.setText(
                    String.format(
                            getString(
                                    R.string.buy_now_yearly
                            ),
                            price
                    )
            );
        }
    }


    // ---------------------------------------------------------
    // Purchase update
    // ---------------------------------------------------------

    @Override
    public void onPurchasesUpdated(
            BillingResult billingResult,
            @Nullable List<Purchase> list) {


        if (billingResult.getResponseCode()
                == BillingClient.BillingResponseCode.OK
                && list != null) {


            for (Purchase purchase : list) {

                handlePurchase(purchase);
            }


        } else if (billingResult.getResponseCode()
                == BillingClient.BillingResponseCode.USER_CANCELED) {

            Log.d(
                    TAG,
                    "User cancelled purchase"
            );


        } else {

            Log.e(
                    TAG,
                    "Purchase failed: "
                            + billingResult.getDebugMessage()
            );
        }
    }


    // ---------------------------------------------------------
    // Handle purchase
    // ---------------------------------------------------------

    private void handlePurchase(Purchase purchase) {

        if (!Constants.IS_ORDER_REAL) {
            return;
        }


        if (purchase.getPurchaseState()
                != Purchase.PurchaseState.PURCHASED) {

            return;
        }


        List<String> products =
                purchase.getProducts();


        /*
         * Both monthly and yearly now contain:
         *
         * premium_subscription
         */
        if (!products.contains(
                Constants.PRODUCT_ID_PREMIUM)) {

            return;
        }


        finalPurchase = purchase;


        /*
         * Determine which plan was purchased based on
         * which button/offer the user selected.
         */
        if (whichBuyNow
                == Constants.BUY_NOW_YEARLY) {


            prefManager.setOrderIdPremiumYearly(
                    purchase.getOrderId()
            );


        } else if (whichBuyNow
                == Constants.BUY_NOW_MONTHLY) {


            prefManager.setOrderIdPremiumMonthly(
                    purchase.getOrderId()
            );
        }


        // -----------------------------------------------------
        // Acknowledge
        // -----------------------------------------------------

        if (!purchase.isAcknowledged()) {


            AcknowledgePurchaseParams
                    acknowledgePurchaseParams =

                    AcknowledgePurchaseParams
                            .newBuilder()

                            .setPurchaseToken(
                                    purchase.getPurchaseToken()
                            )

                            .build();


            billingClient.acknowledgePurchase(
                    acknowledgePurchaseParams,
                    this
            );


        } else {


            if (whichBuyNow
                    == Constants.BUY_NOW_YEARLY) {

                allDone();


            } else if (whichBuyNow
                    == Constants.BUY_NOW_MONTHLY) {

                allDoneMonthly();
            }
        }
    }


    // ---------------------------------------------------------
    // Dummy purchase
    // ---------------------------------------------------------

    private void handleDummyPurchase(
            DummyPurchaseModel dummyPurchaseModel,
            int whichBuyNow) {


        this.whichBuyNow = whichBuyNow;


        if (whichBuyNow
                == Constants.BUY_NOW_YEARLY) {


            allDone();


            prefManager.setOrderIdPremiumYearly(
                    dummyPurchaseModel.getOrderId()
            );


        } else {


            allDoneMonthly();


            prefManager.setOrderIdPremiumMonthly(
                    dummyPurchaseModel.getOrderId()
            );
        }
    }


    // ---------------------------------------------------------
    // Both premium
    // ---------------------------------------------------------

    private void allDoneBoth() {

        prefManager.setPremiumMonthly(true);

        prefManager.setPremiumYearly(true);

        prefManager.setPurchasedPlanName(
                Constants.RESTORE_PREMIUM_BOTH
        );

        topicSubscription();

        finishWithResult();
    }


    // ---------------------------------------------------------
    // Monthly completed
    // ---------------------------------------------------------

    private void allDoneMonthly() {

        prefManager.setPremiumMonthly(true);

        prefManager.setPurchasedPlanName(
                whichBuyNow
        );

        topicSubscription();

        finishWithResult();
    }


    // ---------------------------------------------------------
    // Yearly completed
    // ---------------------------------------------------------

    private void allDone() {

        prefManager.setPremiumYearly(true);

        prefManager.setPurchasedPlanName(
                whichBuyNow
        );

        topicSubscription();

        finishWithResult();
    }


    // ---------------------------------------------------------
    // Finish
    // ---------------------------------------------------------

    private void finishWithResult() {

        runOnMainThread(() -> {


            if (Constants.IS_OWN_API_IMPLEMENT) {


                incPb.setVisibility(
                        View.VISIBLE
                );


                orderToApi();


            } else {


                setResult(
                        RESULT_OK
                );


                finish();
            }
        });
    }


    // ---------------------------------------------------------
    // Topic subscription
    // ---------------------------------------------------------

    private void topicSubscription() {

        SubscribeToTopic subscribeToTopic =
                new SubscribeToTopic(context);


        subscribeToTopic
                .doUnsubscribeFromTopic(
                        Constants.SubscribeToTopic.FREE
                );


        if (prefManager.isPremium()) {

            subscribeToTopic
                    .doSubscribeToTopic(
                            Constants.SubscribeToTopic.BOTH_PREMIUM
                    );
        }


        prefManager.setUnsubscribeFromFree(
                true
        );
    }


    // ---------------------------------------------------------
    // Order API
    // ---------------------------------------------------------

    private void orderToApi() {

        OrderToApi orderToApi =
                new OrderToApi(
                        context,
                        new OnApiResult() {


                            @Override
                            public void onApiResponse() {

                                runOnMainThread(() -> {

                                    incPb.setVisibility(
                                            View.GONE
                                    );

                                    openHomeActivity();
                                });
                            }


                            @Override
                            public void onApiFailure() {

                                runOnMainThread(() -> {

                                    incPb.setVisibility(
                                            View.GONE
                                    );
                                });
                            }
                        }
                );


        orderToApi.doOrder(
                finalPurchase,
                whichBuyNow
                        == Constants.BUY_NOW_YEARLY
                        ? Constants.PLAN_PEMIUM_YEARLY
                        : Constants.PLAN_PEMIUM_MONTHLY
        );
    }


    // ---------------------------------------------------------
    // Open Home
    // ---------------------------------------------------------

    private void openHomeActivity() {

        Intent intent =
                new Intent(
                        PremiumActivity.this,
                        HomeActivity.class
                );


        intent.putExtra(
                Constants.EXTRA_PLAN_PAID_SUCCESS,
                whichBuyNow
                        == Constants.BUY_NOW_YEARLY
                        ? Constants.PLAN_PEMIUM_YEARLY
                        : Constants.PLAN_PEMIUM_MONTHLY
        );


        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );


        startActivity(intent);
    }


    // ---------------------------------------------------------
    // Acknowledge response
    // ---------------------------------------------------------

    @Override
    public void onAcknowledgePurchaseResponse(
            BillingResult billingResult) {


        if (billingResult.getResponseCode()
                == BillingClient.BillingResponseCode.OK) {


            runOnMainThread(() -> {


                if (whichBuyNow
                        == Constants.BUY_NOW_YEARLY) {


                    allDone();


                } else if (whichBuyNow
                        == Constants.BUY_NOW_MONTHLY) {


                    allDoneMonthly();
                }
            });
        }
    }


    // ---------------------------------------------------------
    // Feature list
    // ---------------------------------------------------------

    private void setFeatureList() {

        featureModelList =
                new ArrayList<>();


        String[] featureVal =
                getResources()
                        .getStringArray(
                                R.array.feature_val
                        );


        String[] basicVal =
                getResources()
                        .getStringArray(
                                R.array.basic_val
                        );


        TypedArray basicIcon =
                getResources()
                        .obtainTypedArray(
                                R.array.basic_icon
                        );


        TypedArray premiumIcon =
                getResources()
                        .obtainTypedArray(
                                R.array.premium_icon
                        );


        for (int i = 0;
             i < featureVal.length;
             i++) {


            /*
             * OCR is not used.
             */
            if (featureVal[i]
                    .toLowerCase()
                    .contains("ocr")) {

                continue;
            }


            FeatureModel featureModel =
                    new FeatureModel();


            featureModel.setFeature(
                    featureVal[i]
            );


            featureModel.setBasic_val(
                    i < basicVal.length
                            ? basicVal[i]
                            : ""
            );


            featureModel.setBasic_icon(
                    i < basicIcon.length()
                            ? basicIcon.getResourceId(
                            i,
                            0
                    )
                            : 0
            );


            featureModel.setPremium_val(
                    ""
            );


            featureModel.setPremium_icon(
                    premiumIcon.getResourceId(
                            0,
                            0
                    )
            );


            featureModelList.add(
                    featureModel
            );
        }


        basicIcon.recycle();

        premiumIcon.recycle();


        featureRecycler.setLayoutManager(
                new LinearLayoutManager(context)
        );


        featureAdapter =
                new FeatureAdapter(
                        context,
                        featureModelList
                );


        featureRecycler.setAdapter(
                featureAdapter
        );
    }


    // ---------------------------------------------------------
    // Description list
    // ---------------------------------------------------------

    private void setDescriptionList() {

        String[] title =
                getResources()
                        .getStringArray(
                                R.array.description_title
                        );


        String[] description =
                getResources()
                        .getStringArray(
                                R.array.description_detail
                        );


        TypedArray descIcon =
                getResources()
                        .obtainTypedArray(
                                R.array.desc_icon
                        );


        descriptionModelList =
                new ArrayList<>();


        for (int i = 0;
             i < title.length;
             i++) {


            DescriptionModel model =
                    new DescriptionModel();


            model.setTitle(
                    title[i]
            );


            model.setDescription(
                    description[i]
            );


            model.setImage(
                    descIcon.getResourceId(
                            i,
                            0
                    )
            );


            descriptionModelList.add(
                    model
            );
        }


        descIcon.recycle();


        descriptionRecycler.setLayoutManager(
                new LinearLayoutManager(context)
        );


        descriptionAdapter =
                new DescriptionAdapter(
                        context,
                        descriptionModelList
                );


        descriptionRecycler.setAdapter(
                descriptionAdapter
        );
    }
}
