package com.k.multicast.tools

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.k.multicast.R

class ScreenBroadcastService: Service() {
    override fun onCreate() {
        super.onCreate()
    }

    override fun onBind(intent: Intent): IBinder? {
        return ScreenRecordBinder()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.let {
            startNotification()
            val resultCode = intent.getIntExtra("resultCode", 0)
            val resultData = intent.getParcelableExtra<Intent>("resultData")
            if (resultData != null) {
                Log.e("service", "$resultCode")
                val mediaProjectionManager =
                    getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                val mediaProjection =
                    mediaProjectionManager.getMediaProjection(resultCode, resultData)
                ScreenBroadcastUtils.with(this).with(mediaProjection).start(1080, 720)
            }
        }
        return START_STICKY
    }

    //返回的Binder
    inner class ScreenRecordBinder : Binder() {
        //返回Service的方法
        val screenRecordService: ScreenBroadcastService
            get() = this@ScreenBroadcastService
    }

    private fun startNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            //Call Start foreground with notification
            val notificationIntent = Intent(this, ScreenBroadcastService::class.java)
            val pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent, 0)
            val notificationBuilder = NotificationCompat.Builder(this, "156")
                .setLargeIcon(
                    BitmapFactory.decodeResource(
                        resources,
                        R.drawable.ic_launcher_foreground
                    )
                )
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("Starting Service")
                .setContentText("---")
                .setContentIntent(pendingIntent)
            val notification = notificationBuilder.build()
            val channel =
                NotificationChannel("156", "---", NotificationManager.IMPORTANCE_DEFAULT)
            channel.description = "---"
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
            startForeground(
                1,
                notification
            ) //必须使用此方法显示通知，不能使用notificationManager.notify，否则还是会报上面的错误
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopForeground(true)
    }
}