package com.k.multicast.tools

import android.content.Context
import android.net.*
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import java.net.*

class EnhancedNetworkManager(private val context: Context) {
    
    companion object {
        private const val TAG = "EnhancedNetworkManager"
        
        // 支持的接口名称模式
        private val WIFI_PATTERNS = listOf("wlan", "wl", "ap", "p2p")
        private val ETHERNET_PATTERNS = listOf("eth", "usb", "rndis")
        private val CELLULAR_PATTERNS = listOf("rmnet", "ccmni", "wwan")
    }
    
    /**
     * 获取最佳的 IPv4 网络接口
     */
    fun getBestIPv4Interface(): NetworkInterface? {
        Log.d(TAG, "开始查找最佳IPv4网络接口...")
        
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces().toList()
            
            // 1. 优先选择活跃的WiFi接口（IPv4）
            interfaces.firstOrNull { `interface` ->
                `interface`.isUp && 
                !`interface`.isLoopback && 
                `interface`.supportsMulticast() &&
                hasIPv4Address(`interface`) &&
                isWifiInterface(`interface`)
            }?.also { logInterfaceInfo("找到WiFi接口", it) }
            
            // 2. 其次选择以太网接口
            ?: interfaces.firstOrNull { `interface` ->
                `interface`.isUp && 
                !`interface`.isLoopback && 
                `interface`.supportsMulticast() &&
                hasIPv4Address(`interface`) &&
                isEthernetInterface(`interface`)
            }?.also { logInterfaceInfo("找到以太网接口", it) }
            
            // 3. 再次选择其他支持IPv4的接口
            ?: interfaces.firstOrNull { `interface` ->
                `interface`.isUp && 
                !`interface`.isLoopback && 
                `interface`.supportsMulticast() &&
                hasIPv4Address(`interface`)
            }?.also { logInterfaceInfo("找到其他IPv4接口", it) }
            
            // 4. 如果都没有，返回第一个支持组播的接口
            ?: interfaces.firstOrNull { `interface` ->
                `interface`.isUp && 
                !`interface`.isLoopback && 
                `interface`.supportsMulticast()
            }?.also { 
                logInterfaceInfo("找到支持组播的接口(可能IPv6)", it)
                Log.w(TAG, "警告：未找到IPv4接口，使用IPv6接口")
            }
            
            ?: run {
                Log.e(TAG, "未找到任何可用的网络接口")
                null
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "获取网络接口时出错", e)
            null
        }
    }
    
    /**
     * 获取指定接口的IPv4地址
     */
    fun getIPv4Address(interfaceName: String): InetAddress? {
        return try {
            val networkInterface = NetworkInterface.getByName(interfaceName)
            networkInterface?.inetAddresses?.toList()
                ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
        } catch (e: Exception) {
            Log.e(TAG, "获取IPv4地址失败", e)
            null
        }
    }
    
    /**
     * 获取所有可用的IPv4地址
     */
    fun getAllIPv4Addresses(): List<Pair<String, InetAddress>> {
        val result = mutableListOf<Pair<String, InetAddress>>()
        
        try {
            NetworkInterface.getNetworkInterfaces().toList().forEach { iface ->
                if (iface.isUp && !iface.isLoopback) {
                    iface.inetAddresses.toList()
                        .filter { it is Inet4Address && !it.isLoopbackAddress }
                        .forEach { addr ->
                            result.add(iface.name to addr)
                        }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "获取所有IPv4地址失败", e)
        }
        
        return result
    }
    
    /**
     * 使用Android ConnectivityManager获取活跃网络信息
     */
    @RequiresApi(Build.VERSION_CODES.M)
    fun getActiveNetworkInfo(): ActiveNetworkInfo? {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        
        return try {
            val network = connectivityManager.activeNetwork
            val capabilities = connectivityManager.getNetworkCapabilities(network)
            val linkProperties = connectivityManager.getLinkProperties(network)
            
            if (capabilities != null && linkProperties != null) {
                ActiveNetworkInfo(
                    transportTypes = getTransportTypes(capabilities),
                    isMetered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
                    dnsServers = linkProperties.dnsServers.map { it.hostAddress },
                    linkAddresses = linkProperties.linkAddresses.map { it.toString() },
                    interfaceName = linkProperties.interfaceName
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "获取活跃网络信息失败", e)
            null
        }
    }
    
    /**
     * 创建绑定到特定IPv4地址的Socket
     */
    fun createBoundSocket(port: Int = 0, bindAddress: String = "0.0.0.0"): DatagramSocket? {
        return try {
            val address = InetAddress.getByName(bindAddress)
            val socket = DatagramSocket(port, address)
            
            Log.d(TAG, "创建Socket绑定到: ${socket.localAddress}:${socket.localPort}")
            socket
        } catch (e: Exception) {
            Log.e(TAG, "创建绑定Socket失败", e)
            null
        }
    }
    
    /**
     * 创建绑定到特定接口的MulticastSocket
     */
    fun createBoundMulticastSocket(
        port: Int,
        interfaceName: String? = null
    ): MulticastSocket? {
        return try {
            val socket = if (interfaceName != null) {
                // 绑定到特定接口
                val networkInterface = NetworkInterface.getByName(interfaceName)
                val ipv4Address = getIPv4Address(interfaceName)
                
                if (ipv4Address != null) {
                    Log.d(TAG, "绑定到接口 $interfaceName, IP: $ipv4Address")
                    MulticastSocket(InetSocketAddress(ipv4Address, port))
                } else {
                    Log.w(TAG, "接口 $interfaceName 无IPv4地址，使用端口绑定")
                    MulticastSocket(port)
                }
            } else {
                // 使用默认绑定
                MulticastSocket(port)
            }
            
            // 设置网络接口（用于发送）
            if (interfaceName != null) {
                try {
                    val networkInterface = NetworkInterface.getByName(interfaceName)
                    if (networkInterface != null) {
                        socket.networkInterface = networkInterface
                        Log.d(TAG, "设置发送接口为: ${networkInterface.displayName}")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "设置网络接口失败", e)
                }
            }
            
            // 设置TTL
            socket.timeToLive = 64
            
            Log.d(TAG, "MulticastSocket创建成功: ${socket.localAddress}:${socket.localPort}")
            socket
            
        } catch (e: Exception) {
            Log.e(TAG, "创建MulticastSocket失败", e)
            null
        }
    }
    
    // 辅助方法
    private fun hasIPv4Address(`interface`: NetworkInterface): Boolean {
        return `interface`.inetAddresses.toList().any { it is Inet4Address && !it.isLoopbackAddress }
    }
    
    private fun isWifiInterface(`interface`: NetworkInterface): Boolean {
        return WIFI_PATTERNS.any { `interface`.name.startsWith(it) }
    }
    
    private fun isEthernetInterface(`interface`: NetworkInterface): Boolean {
        return ETHERNET_PATTERNS.any { `interface`.name.startsWith(it) }
    }
    
    private fun isCellularInterface(`interface`: NetworkInterface): Boolean {
        return CELLULAR_PATTERNS.any { `interface`.name.startsWith(it) }
    }
    
    private fun logInterfaceInfo(message: String, `interface`: NetworkInterface) {
        Log.d(TAG, "$message: ${`interface`.name}")
        Log.d(TAG, "  显示名称: ${`interface`.displayName}")
        Log.d(TAG, "  是否启用: ${`interface`.isUp}")
        Log.d(TAG, "  是否回环: ${`interface`.isLoopback}")
        Log.d(TAG, "  支持组播: ${`interface`.supportsMulticast()}")
        
        val ipv4Addresses = `interface`.inetAddresses.toList()
            .filter { it is Inet4Address }
            .map { it.hostAddress }
        
        val ipv6Addresses = `interface`.inetAddresses.toList()
            .filter { it is Inet6Address }
            .map { it.hostAddress }
        
        Log.d(TAG, "  IPv4地址: ${ipv4Addresses.joinToString(", ")}")
        Log.d(TAG, "  IPv6地址: ${ipv6Addresses.joinToString(", ")}")
    }
    
    @RequiresApi(Build.VERSION_CODES.M)
    private fun getTransportTypes(capabilities: NetworkCapabilities): List<String> {
        val transports = mutableListOf<String>()
        
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) transports.add("WIFI")
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) transports.add("CELLULAR")
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) transports.add("ETHERNET")
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) transports.add("VPN")
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) transports.add("BLUETOOTH")
        
        return transports
    }
    
    data class ActiveNetworkInfo(
        val transportTypes: List<String>,
        val isMetered: Boolean,
        val dnsServers: List<String>,
        val linkAddresses: List<String>,
        val interfaceName: String?
    )
}