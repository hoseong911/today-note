package io.github.hoseong911.todaynote;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;

/** 15분마다 새로 받는다(안드로이드가 허락하는 가장 잦은 간격). */
public final class SyncJob extends JobService {
    static void plan(Context c) {
        JobScheduler j = c.getSystemService(JobScheduler.class);
        if (j.getPendingJob(1) == null) j.schedule(new JobInfo.Builder(1, new ComponentName(c, SyncJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15 * 60000L).setPersisted(true).build());
        tick(c);
    }
    static void soon(Context c, long wait) {
        c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(2, new ComponentName(c, SyncJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(wait).build());
    }
    static void stop(Context c) { c.getSystemService(JobScheduler.class).cancelAll(); c.getSystemService(AlarmManager.class).cancel(alarm(c)); }

    private static PendingIntent alarm(Context c) {
        return PendingIntent.getBroadcast(c, 9, new Intent(c, Act.class).setAction("tick"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    /** 다음 종이 칠 때 다시 그린다. RTC 라서 꺼진 화면을 깨우지 않는다. */
    static void tick(Context c) {
        AlarmManager m = c.getSystemService(AlarmManager.class);
        LocalDateTime next = Model.nextTick(Store.doc(c, "settings"), LocalDateTime.now());
        long at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + 500;
        if (android.os.Build.VERSION.SDK_INT < 31 || m.canScheduleExactAlarms()) m.setExact(AlarmManager.RTC, at, alarm(c)); else m.set(AlarmManager.RTC, at, alarm(c));
    }

    /** 배경 화면이 보이는 동안 1분마다. 바뀐 것이 있을 때만 다시 그려 위젯 목록이 맨 위로 굴러 올라가지 않게 한다 */
    static void look(Context c) {
        if (!Store.signedIn(c)) return;
        String was = Store.all(c);
        try { Api.docs(c); Store.sp(c).edit().putBoolean("fail", false).apply(); }
        catch (Api.Denied e) { Store.signOut(c); }
        catch (Exception e) { return; }   // 끊겼으면 받아 둔 것을 그대로 둔다
        try { Api.meal(c); } catch (Exception e) { /* 다음에 다시 받는다 */ }
        if (System.currentTimeMillis() - Store.sp(c).getLong("wxAt", 0) > 25 * 60000L) try { Api.weather(c); } catch (Exception e) { /* 옛 날씨를 둔다 */ }
        if (!was.equals(Store.all(c))) { Draw.all(c); tick(c); }
    }
    /** 날씨나 급식을 못 받아도 수첩 자료를 받았으면 받은 것으로 본다. */
    static boolean sync(Context c, boolean force) {
        boolean ok = true;
        if (Store.signedIn(c)) {
            try { Api.docs(c); Store.justDone(c, new HashSet<>()); }
            catch (Api.Denied e) { Store.signOut(c); ok = false; }
            catch (Exception e) { ok = false; }
            try { Api.meal(c); } catch (Exception e) { /* 다음에 다시 받는다 */ }
            if (Store.signedIn(c)) Store.sp(c).edit().putBoolean("fail", !ok).apply();
        }
        if (force || System.currentTimeMillis() - Store.sp(c).getLong("wxAt", 0) > 25 * 60000L) try { Api.weather(c); } catch (Exception e) { /* 옛 날씨를 둔다 */ }
        Draw.all(c); tick(c);
        return ok;
    }
    @Override public boolean onStartJob(JobParameters p) {
        if (!Draw.any(this)) { stop(this); return false; }
        Act.LINE.execute(() -> { boolean ok = false; try { ok = sync(getApplicationContext(), false); } finally { jobFinished(p, !ok && Store.signedIn(this) && p.getJobId() == 2); } });
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return false; }
}
