package ua.outage.widget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/**
 * Status of an update install, sent by PackageInstaller through our own PendingIntent. Not
 * exported, so no other app can make us launch the intent it carries.
 */
public class InstallReceiver extends BroadcastReceiver {
    @Override
    @SuppressWarnings("deprecation") // getParcelableExtra(String, Class) needs API 33.
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        switch (status) {
            case PackageInstaller.STATUS_PENDING_USER_ACTION:
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                break;
            case PackageInstaller.STATUS_SUCCESS:
            case PackageInstaller.STATUS_FAILURE_ABORTED: // The user tapped Cancel.
                break;
            case PackageInstaller.STATUS_FAILURE_CONFLICT:
                // Typically a different signing key (e.g. a debug build is installed).
                toast(context, context.getString(R.string.update_conflict));
                break;
            default:
                String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                toast(context, message != null ? message : String.valueOf(status));
        }
    }

    private static void toast(Context context, String reason) {
        Toast.makeText(context, context.getString(R.string.update_failed, reason), Toast.LENGTH_LONG).show();
    }
}
