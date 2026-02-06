package com.k.multicast.tools

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.appcompat.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat


class PermissionUtils {

    companion object {
        val PERMISSION_REQUEST_CODE = 0x123

        val requiredPermissions = arrayOf(
            Manifest.permission.INTERNET,
            Manifest.permission.ACCESS_NETWORK_STATE,
            Manifest.permission.CHANGE_WIFI_MULTICAST_STATE,
//            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.ACCESS_WIFI_STATE,
            Manifest.permission.CHANGE_WIFI_STATE,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )

        /**
         * 检查是否已授予所有必要权限
         */
        fun hasAllPermissions(context: Context): Boolean {
            return requiredPermissions.all {
                Log.e("permission", "$it - ${ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED}")
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        }

        /**
         * 检查是否需要请求存储权限
         */
        fun needsStoragePermission(): Boolean {
            return Build.VERSION.SDK_INT <= Build.VERSION_CODES.P
        }

        fun requestPermission(activity: Activity) {
            ActivityCompat.requestPermissions(
                activity,
                requiredPermissions,
                PERMISSION_REQUEST_CODE
            )
        }

        /**
         * 显示权限解释对话框
         */
        fun showPermissionRationale(activity: Activity, permission: String) {
            AlertDialog.Builder(activity)
                .setTitle("权限说明")
                .setMessage("需要${getPermissionDescription(permission)}权限才能正常使用组播功能")
                .setPositiveButton("确定") { _, _ ->
                    ActivityCompat.requestPermissions(
                        activity,
                        arrayOf(permission),
                        PERMISSION_REQUEST_CODE
                    )
                }
                .setNegativeButton("取消", null)
                .show()
        }

        private fun getPermissionDescription(permission: String): String {
            return when (permission) {
                Manifest.permission.WRITE_EXTERNAL_STORAGE -> "存储"
                Manifest.permission.ACCESS_FINE_LOCATION -> "位置"
                Manifest.permission.CHANGE_WIFI_MULTICAST_STATE -> "Wi-Fi 组播"
                else -> "相关"
            }
        }
    }
}