package com.k.multicast

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.k.multicast.databinding.ActivitySecondBinding
import com.k.multicast.tools.MulticastUtils
import com.k.multicast.tools.ScreenBroadcastService
import com.k.multicast.tools.ScreenBroadcastUtils
import com.k.multicast.tools.ScreenBroadcastUtils.REQ_MEDIA_PROJECTION_SERVICE

class SecondActivity: AppCompatActivity() {
    private lateinit var binding: ActivitySecondBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySecondBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnStartMedia.setOnClickListener {
            val mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjectionManager.createScreenCaptureIntent().apply {
                startActivityForResult(this, REQ_MEDIA_PROJECTION_SERVICE)
            }
        }

        binding.btnStopMedia.setOnClickListener {
            ScreenBroadcastUtils.stop()
        }

        binding.btnStartMulticastSend.setOnClickListener {
            MulticastUtils.sendMultiPacket(("hello").toByteArray(charset = Charsets.UTF_8), "224.0.3.231")
        }

        binding.btnStopMulticastSend.setOnClickListener {
            MulticastUtils.closeHostMulticastSocket()
        }

        binding.btnTestBug.setOnClickListener {
            throw NullPointerException("TEST ------ TEST")
        }
    }


    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        Log.e("main", "$requestCode $resultCode")
        if (requestCode == REQ_MEDIA_PROJECTION_SERVICE && resultCode == RESULT_OK) {
            data?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val intent = Intent(this, ScreenBroadcastService::class.java)
                    intent.putExtra("resultCode", resultCode)
                    intent.putExtra("resultData", it)
                    startForegroundService(intent)
                }
                else {
                    val mediaProjectionManager =
                        getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    val mediaProjection = mediaProjectionManager.getMediaProjection(resultCode, it)
                    ScreenBroadcastUtils.with(this).with(mediaProjection).start(1080, 720)
                }
            }
        }
    }

}
