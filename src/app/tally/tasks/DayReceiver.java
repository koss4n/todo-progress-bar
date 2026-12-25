package app.tally.tasks;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Runs just after midnight, and when the clock or time zone changes, so the widget follows the day. */
public class DayReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        BarWidget.refresh(context);
    }
}
