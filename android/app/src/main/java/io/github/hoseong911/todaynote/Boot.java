package io.github.hoseong911.todaynote;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { if (Draw.any(c)) { SyncJob.plan(c); SyncJob.soon(c, 500); Draw.all(c); } }
}
