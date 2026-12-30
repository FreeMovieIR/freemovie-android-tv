package ir.freemovie.tv.remote

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscoveredTv(
    val name: String,
    val host: String,
    val port: Int,
) {
    val key: String get() = "$host:$port"
}

class TvNsdDiscoverer(context: Context) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val foundMap = LinkedHashMap<String, DiscoveredTv>()

    private val _devices = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val devices: StateFlow<List<DiscoveredTv>> = _devices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    fun start() {
        val manager = nsdManager ?: return
        if (discoveryListener != null) return
        synchronized(foundMap) {
            foundMap.clear()
        }
        _devices.value = emptyList()
        _isScanning.value = true

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {
                _isScanning.value = true
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType?.contains("_freemovie._tcp") != true) return
                resolveService(manager, serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val targetName = serviceInfo.serviceName
                synchronized(foundMap) {
                    val toRemove = foundMap.entries.filter { it.value.name == targetName }.map { it.key }
                    toRemove.forEach { foundMap.remove(it) }
                    _devices.value = foundMap.values.toList()
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isScanning.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
                stop()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
            }
        }
        discoveryListener = listener
        runCatching {
            manager.discoverServices(RemoteNsdAdvertiser.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            discoveryListener = null
            _isScanning.value = false
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveService(manager: NsdManager, serviceInfo: NsdServiceInfo) {
        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceResolved(info: NsdServiceInfo) {
                val host = info.host?.hostAddress ?: return
                val port = info.port.takeIf { it > 0 } ?: return
                val name = info.serviceName?.takeIf { it.isNotBlank() } ?: "FreeMovie TV"
                val device = DiscoveredTv(name = name, host = host, port = port)
                synchronized(foundMap) {
                    foundMap[device.key] = device
                    _devices.value = foundMap.values.toList()
                }
            }
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                manager.resolveService(serviceInfo, resolveListener)
            } else {
                manager.resolveService(serviceInfo, resolveListener)
            }
        }
    }

    fun stop() {
        val listener = discoveryListener ?: return
        discoveryListener = null
        _isScanning.value = false
        runCatching {
            nsdManager?.stopServiceDiscovery(listener)
        }
    }
}
