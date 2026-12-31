package com.geely.lynkassistant;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 开机后补一次卡片重绘。
 *
 * <p>卡片内容只有运行时生成的图标位图，没有做持久化；system_server 重启后
 * 桌面上只剩 {@code initialLayout} 占位帧，靠这一发广播把真图标补回去
 * （UpdatePeriodMillis=0，不能指望系统周期刷新）。
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            BaseCardWidget.refreshAll(context);
        } catch (Throwable ignored) {
            // 车机可能限制后台广播，失败就等下次打开应用时刷新
        }
    }
}
