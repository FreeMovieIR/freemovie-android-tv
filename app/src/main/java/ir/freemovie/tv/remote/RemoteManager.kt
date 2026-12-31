package ir.freemovie.tv.remote

import android.content.Context
import android.os.Build
import ir.freemovie.tv.core.database.MyListDao
import ir.freemovie.tv.core.database.TitleDao
import ir.freemovie.tv.core.database.WatchProgressDao
import ir.freemovie.tv.data.CatalogRepository
import java.net.Inet4Address
import java.net.NetworkInterface

class RemoteManager(
    context: Context,
    catalogRepository: CatalogRepository,
    watchProgressDao: WatchProgressDao? = null,
    myListDao: MyListDao? = null,
    titleDao: TitleDao? = null,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val tvName = buildTvName()
    private val auth = RemoteAuth(initialPin = prefs.getString(KEY_PIN, null)).also {
        prefs.edit().putString(KEY_PIN, it.pin).apply()
    }
    private val server = RemoteServer(
        context = context.applicationContext,
        auth = auth,
        catalogRepository = catalogRepository,
        watchProgressDao = watchProgressDao,
        myListDao = myListDao,
        titleDao = titleDao,
        tvName = tvName,
        stremioAddonEnabled = { prefs.getBoolean(KEY_STREMIO_ENABLED, true) },
    )
    private val nsd = RemoteNsdAdvertiser(context.applicationContext)

    fun setStremioAddonEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STREMIO_ENABLED, enabled).apply()
    }

    fun startIfEnabled() {
        val enabled = prefs.getBoolean(KEY_ENABLED, true)
        if (enabled) start() else publishStopped()
    }

    fun start() {
        prefs.edit().putBoolean(KEY_ENABLED, true).apply()
        val port = server.start(RemoteServer.DEFAULT_PORT)
        nsd.register(tvName, port)
        RemoteCommandBus.updateStatus(
            RemoteServerStatus(
                running = true,
                ipAddress = findLocalIpv4().orEmpty(),
                port = port,
                pin = auth.pin,
                pairedCount = auth.pairedCount,
                tvName = tvName,
            ),
        )
    }

    fun stop() {
        prefs.edit().putBoolean(KEY_ENABLED, false).apply()
        nsd.unregister()
        server.stop()
        publishStopped()
    }

    fun regeneratePin(): String {
        val next = auth.regeneratePinAndRevokeAll()
        prefs.edit().putString(KEY_PIN, next).apply()
        RemoteCommandBus.updateStatus(
            RemoteCommandBus.status.value.copy(
                pin = next,
                pairedCount = 0,
            ),
        )
        return next
    }

    private fun publishStopped() {
        RemoteCommandBus.updateStatus(
            RemoteServerStatus(
                running = false,
                ipAddress = findLocalIpv4().orEmpty(),
                port = RemoteServer.DEFAULT_PORT,
                pin = auth.pin,
                pairedCount = auth.pairedCount,
                tvName = tvName,
            ),
        )
    }

    private fun buildTvName(): String {
        val model = Build.MODEL?.trim().orEmpty()
        return if (model.isNotBlank() && model.length <= 24) "FreeMovie TV ($model)" else "FreeMovie TV"
    }

    private fun findLocalIpv4(): String? {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "freemovie_remote"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_PIN = "pairing_pin"
        private const val KEY_STREMIO_ENABLED = "stremio_addon_enabled"
    }
}
