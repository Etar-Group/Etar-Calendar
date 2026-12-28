package com.android.calendar.alerts;

import android.app.Notification;
import android.content.Context;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.concurrent.futures.CallbackToFutureAdapter;
import androidx.work.ForegroundInfo;
import androidx.work.ListenableWorker;
import androidx.work.WorkerParameters;

import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import ws.xsoh.etar.R;

/**
 * Worker class to handle calendar alerts processing.
 * Runs as expedited work. It must not call setForegroundAsync itself: since Android 12 an app in
 * the background may not start a foreground service, unless it is exempt from battery optimization.
 */
public class AlertWorker extends ListenableWorker {

    public static final String KEY_ACTION = "action";
    private static final int FOREGROUND_NOTIFICATION_ID = 1337; // Make sure this ID is unique
    private static final String TAG = "AlertWorker";

    private final ExecutorService mBackgroundExecutor = Executors.newSingleThreadExecutor();
    private final AtomicReference<CallbackToFutureAdapter.Completer<Result>> mWorkCompleter = new AtomicReference<>();

    public AlertWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    /**
     * Creates the ForegroundInfo required to run the worker in the foreground.
     * This method is responsible for creating the notification channel and the notification.
     *
     * @return A ListenableFuture that resolves to ForegroundInfo or an exception if creation fails.
     */
    @NonNull
    private ListenableFuture<ForegroundInfo> createForegroundInfoAsync() {
        return CallbackToFutureAdapter.getFuture(completer -> {
            mBackgroundExecutor.execute(() -> {
                try {
                    Log.d(TAG, "Creating foreground info...");
                    AlertService.createChannels(getApplicationContext());
                    Notification notification = AlertService.buildForegroundNotification(
                            getApplicationContext(),
                            getApplicationContext().getString(R.string.foreground_notification_title),
                            R.drawable.stat_notify_refresh_events,
                            AlertService.FOREGROUND_CHANNEL_ID
                    );
                    Log.d(TAG, "Foreground info created successfully.");
                    int foregroundServiceTypeForInfo;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        foregroundServiceTypeForInfo = ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED;
                    } else {
                        foregroundServiceTypeForInfo = 0;
                    }
                    completer.set(new ForegroundInfo(FOREGROUND_NOTIFICATION_ID, notification, foregroundServiceTypeForInfo));

                } catch (Exception e) {
                    // Log the full exception that occurred during notification/channel creation
                    Log.e(TAG, "Failed to create ForegroundInfo for AlertWorker.", e);
                    completer.setException(e); // Propagate the specific exception
                }
            });
            // This string is used for debugging purposes by CallbackToFutureAdapter.
            return "createForegroundInfoAsync for AlertWorker";
        });
    }

    // Expedited work runs as a foreground service before Android 12.
    @NonNull
    @Override
    public ListenableFuture<ForegroundInfo> getForegroundInfoAsync() {
        return createForegroundInfoAsync();
    }

    @NonNull
    @Override
    public ListenableFuture<Result> startWork() {
        ListenableFuture<Result> workFuture = CallbackToFutureAdapter.getFuture(completer -> {
            mWorkCompleter.set(completer); // Store completer for cancellation

            performActualWork(completer);

            // This string is used for debugging purposes by CallbackToFutureAdapter.
            return "startWork for AlertWorker";
        });

        // Add a listener to handle WorkManager cancellation
        workFuture.addListener(() -> {
            if (isStopped()) {
                Log.i(TAG, "Work future cancelled. Shutting down executor and cleaning up.");
                // Ensure any ongoing work in mBackgroundExecutor is stopped if possible.
                mBackgroundExecutor.shutdownNow();
            }
        }, Runnable::run);

        return workFuture;
    }

    private void performActualWork(@NonNull CallbackToFutureAdapter.Completer<Result> completer) {
        mBackgroundExecutor.execute(() -> {
            if (isStopped()) {
                Log.i(TAG, "Work cancelled before actual work execution.");
                completer.set(Result.failure());
                return;
            }

            Log.d(TAG, "Performing actual alert processing work.");
            String action = getInputData().getString(AlertWorker.KEY_ACTION);
            if (TextUtils.isEmpty(action)) {
                Log.e(TAG, "Missing action in input data for AlertWorker.");
                completer.set(Result.failure());
                return;
            }

            try {
                // A notification for a calendar without a channel would be dropped
                AlertService.createChannels(getApplicationContext());
                // Delegate the entire logic to the static AlertService class
                AlertService.handleAction(getApplicationContext(), action);
                Log.d(TAG, "Alert action '" + action + "' processed successfully.");
                if (!isStopped()) {
                    completer.set(Result.success());
                } else {
                    Log.i(TAG, "Work cancelled during actual work execution.");
                    completer.set(Result.failure());
                }
            } catch (Exception e) {
                Log.e(TAG, "Error while processing alert action: " + action, e);
                if (!isStopped()) {
                    completer.set(Result.retry());
                } else {
                    Log.i(TAG, "Work cancelled during actual work execution after an error.");
                    completer.set(Result.failure());
                }
            }
        });
    }

    @Override
    public void onStopped() {
        super.onStopped();
        Log.i(TAG, "onStopped called for AlertWorker. Attempting to interrupt background work.");
        CallbackToFutureAdapter.Completer<Result> completer = mWorkCompleter.getAndSet(null);
        if (completer != null) {
            completer.set(Result.failure());
        }
        mBackgroundExecutor.shutdownNow();
    }
}
