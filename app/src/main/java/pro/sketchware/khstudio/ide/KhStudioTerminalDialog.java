package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.content.Intent;

public class KhStudioTerminalDialog {

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;
        Intent intent = new Intent(activity, KhStudioTerminalActivity.class);
        if (scId != null) {
            intent.putExtra(KhStudioTerminalActivity.EXTRA_SC_ID, scId);
        }
        activity.startActivity(intent);
    }
}
