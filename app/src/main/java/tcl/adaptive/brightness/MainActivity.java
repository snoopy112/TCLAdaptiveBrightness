package tcl.adaptive.brightness;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        if (LightSensor.isRunning()) {
            stopService(new Intent(getApplicationContext(), LightSensor.class));
            Toast.makeText(getApplicationContext(), getResources().getString(R.string.stop), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        startForegroundService(new Intent(getApplicationContext(), LightSensor.class));
        Toast.makeText(getApplicationContext(), getResources().getString(R.string.start), Toast.LENGTH_SHORT).show();
        finish();
    }
}