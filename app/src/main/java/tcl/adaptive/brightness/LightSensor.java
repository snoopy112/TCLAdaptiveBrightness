package tcl.adaptive.brightness;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Foreground service that listens to the ambient light sensor and adjusts the TV backlight.
 *
 * <p>The sensor produces a very high event rate, so a backlight change is committed
 * only after the same computed level has been observed {@link #POLL_STEPS} times in a row.
 * This filters out flicker and avoids spamming the vendor Binder service.
 */
public class LightSensor extends Service implements SensorEventListener {

    private static final String TAG = "LightSensor";
    private static final String CHANNEL_ID = "tcl_adaptive_brightness";
    private static final int NOTIFICATION_ID = 1;
    private static final int POLL_STEPS = 3;

    private static volatile boolean running;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private SensorManager sensorManager;
    private Sensor sensor;
    private int limitLow = 0;
    private int limitHigh = 100;
    private int lastValue = -1;
    private int lastComittedValue = -1;
    private int pollCount = 0;

    @Override
    public void onCreate() {
        super.onCreate();

        running = true;

        limitLow = Math.max(limitLow, getResources().getInteger(R.integer.limit_low));
        limitHigh = Math.min(limitHigh, getResources().getInteger(R.integer.limit_high));

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        sensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT);
        if (sensor != null) {
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_FASTEST);
        }

        NotificationChannel notificationChannel = new NotificationChannel(
                CHANNEL_ID,
                getResources().getString(R.string.app_name),
                NotificationManager.IMPORTANCE_LOW
        );
        NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.createNotificationChannel(notificationChannel);
        }
        try {
            startForeground(NOTIFICATION_ID, new Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle(getResources().getString(R.string.app_name))
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .build()
            );
        } catch (RuntimeException e) {
            Log.e(TAG, "Cannot start foreground service", e);
            stopSelf();
        }
    }

    /**
     * Returns whether the service is currently active. The flag is mirrored from the
     * service lifecycle and is read by {@link MainActivity} to decide between
     * starting and stopping the service.
     */
    public static boolean isRunning() {
        return running;
    }

    /**
     * Binder calls are blocking, so the probe runs off the main thread.
     */
    private void runSetBacklight(int value) {
        executor.execute(() -> {
            int res = BacklightClient.setBacklight(
                    BacklightClient.APPLY_CURRENT, value, BacklightClient.ACT_EXEC_SAVE
            );
            Log.d(TAG, "setBacklight() result: " + res);
        });
    }

    private void runGetBacklight() {
        executor.execute(() -> {
            int res = BacklightClient.readBacklight();
            Log.d(TAG, "getBacklight() value: " + res);
        });
    }

    /**
     * Converts the raw sensor value (0..65535) to a backlight value (0..100).
     * The result is quantized to steps of 5 to keep the number of distinct
     * backlight levels small.
     *
     * <p>The sensor driver reports the light level in {@code event.values[1]};
     * {@code event.values[0]} contains a different, unrelated channel (&lt;0-255&gt;)
     * and must not be used here.
     */
    private int convertSensorData(float data) {
        // 10-step variant: (int) ((data * 11) / 65535) * 10;  // 0:100:10
        return (int) ((data * 21) / 65535) * 5;  // 0:100:5
    }

    @Override
    public final void onAccuracyChanged(Sensor sensor, int accuracy) {
        // The ambient light sensor accuracy is not used for backlight control.
    }

    @Override
    public final void onSensorChanged(SensorEvent event) {
        float data = event.values[1];
        Log.d(TAG, "Sensor data: " + data);

        int bl = convertSensorData(data);

        if (bl >= limitHigh) {
            bl = limitHigh;
        } else if (bl <= limitLow) {
            bl = limitLow;
        }

        if (bl != lastValue) {
            lastValue = bl;
            pollCount = 0;
        } else {
            pollCount++;
        }

        if (pollCount > POLL_STEPS) {
            if (lastValue != lastComittedValue) {
                runSetBacklight(lastValue);
                lastComittedValue = lastValue;
            }
            pollCount = 0;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
        running = false;
        // Unregister the listener so no events reach a destroyed service.
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        sensorManager = null;
        sensor = null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return Service.START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}