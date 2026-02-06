package com.k.multicast.tools

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import java.io.IOException
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

object MulticastUtils {
    private const val TAG = "multicast"
    private const val PORT = 11665
    private const val SOCKET_TIMEOUT = 0
    private const val BUFFER_SIZE = 8192

    private val keepReceive = AtomicBoolean(false)
    private var multiLock: WifiManager.MulticastLock? = null
    private var multicastSocket: MulticastSocket? = null
    private var groupAddress: InetAddress? = null
    private var networkManager: EnhancedNetworkManager? = null
    private var hostSocket: MulticastSocket? = null

    /** ---------- LOCK ---------- */
    fun initLock(context: Context): MulticastUtils {
        if (context != null) {
            val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
            multiLock = wifiManager.createMulticastLock(TAG)
            multiLock!!.setReferenceCounted(true)
            networkManager = EnhancedNetworkManager(context)
        }
        return this
    }

    fun acquireLock() {
        if (multiLock == null) {
            e("multiLock == null")
            return
        }

        if (multiLock != null && !multiLock!!.isHeld) {
            multiLock!!.acquire()
            i("MulticastLock acquired - ${multiLock?.isHeld}")
        }
    }

    fun releaseLock() {
        if (multiLock != null && multiLock!!.isHeld) {
            multiLock!!.release()
            i("MulticastLock released")
        }
    }

    fun isLockHeld(): Boolean {
        return  multiLock != null && multiLock!!.isHeld
    }
    /** ---------- ---- ---------- */

    /** ---------- Receive ---------- */
    fun startReceive(address: String, onMessageReceived: (ByteArray, Int, Int, InetAddress) -> Unit, onError: (Exception) -> Unit) {
        try {
            if (keepReceive.get())
                return
            keepReceive.set(true)
            // 创建组播地址对象
            groupAddress = InetAddress.getByName(address)

            // 创建并配置MulticastSocket
            val socketAddress = InetSocketAddress(address, PORT)
            if (!groupAddress!!.isMulticastAddress)
                return
            multicastSocket = MulticastSocket(null)
            multicastSocket!!.reuseAddress = true
            multicastSocket!!.soTimeout = SOCKET_TIMEOUT
//            multicastSocket!!.timeToLive = 255
            multicastSocket!!.bind(socketAddress)
            multicastSocket!!.joinGroup(groupAddress)
            // 加入组播组
//            multicastSocket!!.networkInterface = networkManager?.getBestIPv4Interface()
            i("${networkManager?.getAllIPv4Addresses()}")
            i("${networkManager?.getBestIPv4Interface()}")

            i("Joined multicast group: $address:$PORT")
            i("Group address: $groupAddress")
            i("Local address: ${multicastSocket?.localAddress}")
            i("Local port: ${multicastSocket?.localPort}")

            // 接收数据循环
            val buffer = ByteArray(BUFFER_SIZE)

            Executors.newSingleThreadExecutor().execute {
                while (keepReceive.get() && multicastSocket != null) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        i("Start Received ------ ")

                        // 等待接收数据
                        multicastSocket!!.receive(packet)
                        i("Received from ${packet.address.hostAddress}: ${packet.data} - ${packet.offset} - ${packet.length}")

                        // 回调处理消息
                        onMessageReceived(packet.data, packet.offset, packet.length, packet.address)

                    } catch (e: SocketTimeoutException) {
                        // 超时，检查是否继续运行
                        continue
                    } catch (ex: IOException) {
                        if (keepReceive.get()) {
                            e("Error receiving packet ${ex.toString()}")
                            onError(ex)
                            break
                        }
                    }
                }
            }
        } catch (ex: Exception) {
            e("Failed to setup multicast receiver ${ex.toString()}")
            onError(ex)
        } finally {

        }
    }

    fun stopMulticastReceive() {
        if (keepReceive.get())
            keepReceive.set(false)
        if (multicastSocket != null) {
            if (groupAddress != null) {
                multicastSocket!!.leaveGroup(groupAddress!!)
            }
            multicastSocket!!.close()
            multicastSocket = null
        }
    }
    /** ---------- ------- ---------- */

    /** ---------- Send ---------- */
    fun sendMultiPacket(data: ByteArray, address: String) {
        Executors.newSingleThreadExecutor().execute {
            val hostAddress = InetAddress.getByName(address)
            if (hostSocket == null) {
                hostSocket = MulticastSocket()
                hostSocket!!.timeToLive = 255
                hostSocket!!.reuseAddress = false
                hostSocket!!.sendBufferSize = BUFFER_SIZE
            }
            val dataPacket = DatagramPacket(data, data.size, hostAddress, PORT)
            if (data != null && data.size > 0) {
                hostSocket!!.send(dataPacket)
//                i(
//                    "send - $data - ${data.size} - ${hostAddress.toString()} - $PORT - ${
//                        dataPacket.getAddress().isMulticastAddress()
//                    }"
//                )
//            closeHostMulticastSocket()
            }
        }
    }

    fun closeHostMulticastSocket() {
        if (hostSocket != null) {
            hostSocket!!.close()
            hostSocket = null
        }
    }

    /** ---------- ---- ---------- */

    private fun i(str: String) {
        Log.i(TAG, str)
    }
    private fun e(str: String) {
        Log.e(TAG, str)
    }
}