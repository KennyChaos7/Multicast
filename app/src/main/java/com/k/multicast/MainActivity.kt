package com.k.multicast

//import com.k.multicast.tools.NettyUtils
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.exoplayer.SimpleExoPlayer
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.ts.H264Reader
import com.k.multicast.databinding.ActivityMainBinding
import com.k.multicast.tools.MulticastUtils
import com.k.multicast.tools.PermissionUtils
import com.k.multicast.tools.ScreenBroadcastService
import com.k.multicast.tools.ScreenBroadcastUtils
import com.k.multicast.tools.ScreenBroadcastUtils.REQ_MEDIA_PROJECTION_SERVICE
import com.shuyu.gsyvideoplayer.player.IjkPlayerManager
import com.shuyu.gsyvideoplayer.player.PlayerFactory
import tv.danmaku.ijk.media.exo2.Exo2PlayerManager


class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        PermissionUtils.requestPermission(this)
        Log.e("permission", "${PermissionUtils.hasAllPermissions(this)}")
        binding.btnStartMedia.setOnClickListener {
            val mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjectionManager.createScreenCaptureIntent().apply {
                startActivityForResult(this, REQ_MEDIA_PROJECTION_SERVICE)
            }
        }

        binding.btnStopMedia.setOnClickListener {
            ScreenBroadcastUtils.stop()
        }

        binding.btnStartMulticast.setOnClickListener {
            if (PermissionUtils.hasAllPermissions(this)) {
                MulticastUtils.initLock(this)
                MulticastUtils.acquireLock()
                MulticastUtils.startReceive("224.0.3.231",
                    {data, offset, length, address ->
                        runOnUiThread {
                            Toast.makeText(this, "${data.toString()} - $length - ${address.toString()}",
                                Toast.LENGTH_SHORT).show()
                        }
                    },
                    {ex ->
                        ex.printStackTrace()
                    })

//                NettyUtils.startReceive(
//                    "224.0.3.231",
//                    EnhancedNetworkManager(this).getBestIPv4Interface()!!,
//                    {data, offset, length, address ->
//                        runOnUiThread {
//                            Toast.makeText(this, "${data.toString()} - $length - ${address.toString()}",
//                                Toast.LENGTH_SHORT).show()
//                        }
//                    })
            }
        }

        binding.btnStopMulticast.setOnClickListener {
            MulticastUtils.releaseLock()
            MulticastUtils.stopMulticastReceive()
        }
//        PlayerFactory.setPlayManager(IjkPlayerManager::class.java)
        PlayerFactory.setPlayManager(Exo2PlayerManager::class.java)
        binding.gsyVideoPlayer.setUp("udp://@224.0.3.231:11665", false, "")
        binding.gsyVideoPlayer.startPlayLogic()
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
