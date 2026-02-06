//package com.k.multicast.tools
//
//import io.netty.bootstrap.Bootstrap
//import io.netty.bootstrap.ChannelFactory
//import io.netty.channel.ChannelHandlerContext
//import io.netty.channel.ChannelInitializer
//import io.netty.channel.ChannelOption
//import io.netty.channel.EventLoopGroup
//import io.netty.channel.SimpleChannelInboundHandler
//import io.netty.channel.nio.NioEventLoopGroup
//import io.netty.channel.socket.DatagramPacket
//import io.netty.channel.socket.InternetProtocolFamily
//import io.netty.channel.socket.SocketChannel
//import io.netty.channel.socket.nio.NioDatagramChannel
//import io.netty.channel.socket.nio.NioSocketChannel
//import java.net.Inet4Address
//import java.net.InetAddress
//import java.net.InetSocketAddress
//import java.net.NetworkInterface
//import java.net.SocketException
//import java.util.concurrent.Executors
//
//
//object NettyUtils {
//    private const val TAG = "multicast"
//    private const val PORT = 11665
//    private const val SOCKET_TIMEOUT = 0
//    private const val BUFFER_SIZE = 8192
//
//    fun startReceive(address: String, networkInterface: NetworkInterface, callBack: (ByteArray, Int, Int, InetAddress) -> Unit): NettyUtils {
//        Executors.newSingleThreadExecutor().execute {
//            val group: EventLoopGroup = NioEventLoopGroup()
//            try {
//                val groupAddress = InetAddress.getByName(address)
//                // 创建并配置MulticastSocket
//                val socketAddress = InetSocketAddress(address, PORT)
//                val b = Bootstrap()
//                    .group(group)
//                    .localAddress(groupAddress, socketAddress.getPort())
//                    .option<Boolean>(ChannelOption.SO_REUSEADDR, true)
//                    .channel(NioDatagramChannel::class.java)
//                    .handler(object : ChannelInitializer<NioDatagramChannel>() {
//                        @Throws(Exception::class)
//                        public override fun initChannel(ch: NioDatagramChannel) {
//                            ch.pipeline().addLast(MulticastHandler(callBack))
//                        }
//                    })
//
//                val ch = b.bind(socketAddress.getPort()).sync().channel() as NioDatagramChannel
//                ch.joinGroup(socketAddress, networkInterface).sync()
//                ch.closeFuture().await()
//            } catch (e: InterruptedException) {
//                e.printStackTrace()
//            } catch (e: SocketException) {
//                e.printStackTrace()
//            } finally {
//                group.shutdownGracefully()
//            }
//
//        }
//
//        return this
//    }
//
//    private class MulticastHandler(val callBack: (ByteArray, Int, Int, InetAddress) -> Unit): SimpleChannelInboundHandler<DatagramPacket>() {
//        override fun channelRead0(
//            ctx: ChannelHandlerContext,
//            msg: DatagramPacket,
//        ) {
//            callBack(msg.content().array(), 0, msg.content().array().size, msg.sender().address)
//        }
//
//    }
//}