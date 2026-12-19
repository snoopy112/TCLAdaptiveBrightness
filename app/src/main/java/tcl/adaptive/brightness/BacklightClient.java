package tcl.adaptive.brightness;

import android.os.IBinder;
import android.os.Parcel;
import android.util.Log;

import java.lang.reflect.Method;

/**
 * Direct Binder client for the TCL TV PQ service, bypassing the public Android API.
 *
 * <p>The service is registered by a vendor daemon (not by system_server), so
 * {@code android.os.ServiceManager} is accessed via reflection: it is {@code @hide}
 * and unavailable at compile time for third-party apps.
 *
 * <p>Values for {@code type}/{@code act} are the {@code ordinal()}s of the vendor enums
 * (see {@code com.tcl.tv.pq.EnApplyType} / {@code EnTclActType} in com.tcl.tv.display.jar):
 * <ul>
 *   <li>type: 0 = EN_APPLY_CURRENT, 1 = EN_APPLY_ALL_PICMODE</li>
 *   <li>act: 0 = EN_TCL_ACT_EXEC, 1 = EN_TCL_ACT_SAVE, 2 = EN_TCL_ACT_EXEC_SAVE</li>
 * </ul>
 *
 * <p>Every call is a blocking Binder transaction, so it must never run on the main thread.
 */

final class BacklightClient {

    private static final String TAG = "BacklightClient";

    static final String SERVICE_NAME = "tcl_tv_display";

    /** Interface token written into every request; enforced by the vendor daemon. */
    static final String DESCRIPTOR = "com.tcl.tv.display.ITvDisplayManagerService";

    static final int APPLY_CURRENT = 0;
    static final int APPLY_ALL_PICMODE = 1;
    static final int ACT_EXEC = 0;
    static final int ACT_SAVE = 1;
    static final int ACT_EXEC_SAVE = 2;

    /**
     * Binder transaction codes of com.tcl.tv.display.ITvDisplayManagerService, taken from the
     * TRANSACTION_* constants of its generated Stub. Codes are not contiguous and do not follow
     * declaration order (197 methods: getTvInputVideoInfo=1, setAspectRatio=4, setBacklight=100),
     * so they cannot be reproduced from a hand-written AIDL file.
     * Cross-checked against the shell form known to work on the device:
     * adb shell service call tcl_tv_display 100 i32 0 i32 50 i32 2
     */
    static final int TRANSACTION_setBacklight = 100;
    static final int TRANSACTION_getBacklight = 101;


    private static IBinder lookupService() throws Exception {
        Method getService = Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class);
        return (IBinder) getService.invoke(null, SERVICE_NAME);
    }

    /**
     * Calls setBacklight(type, value, act) and returns what the vendor Stub wrote back.
     * Returns -1 if the service is unavailable or the call fails.
     * Blocking, so never call it on the main thread.
     */
    public static int setBacklight(int type, int value, int act) {
        try {
            IBinder binder = lookupService();
            if (binder == null) {
                return -1;
            }
            Parcel data = Parcel.obtain();
            Parcel reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(DESCRIPTOR);
                data.writeInt(type);
                data.writeInt(value);
                data.writeInt(act);
                binder.transact(TRANSACTION_setBacklight, data, reply, 0);
                reply.readException();
                return reply.readInt();
            } finally {
                reply.recycle();
                data.recycle();
            }
        } catch (Throwable t) {
            Log.w(TAG, "setBacklight failed", t);
            return -1;
        }
    }

    /** Reads the current backlight level, or -1 on failure. Blocking, so never call it on the main thread. */
    public static int readBacklight() {
        try {
            IBinder binder = lookupService();
            if (binder == null) {
                return -1;
            }
            Parcel data = Parcel.obtain();
            Parcel reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(DESCRIPTOR);
                binder.transact(TRANSACTION_getBacklight, data, reply, 0);
                reply.readException();
                return reply.readInt();
            } finally {
                reply.recycle();
                data.recycle();
            }
        } catch (Throwable t) {
            Log.w(TAG, "getBacklight failed", t);
            return -1;
        }
    }
}