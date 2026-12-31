package ir.freemovie.tv.remote

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAppsModelsTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun `RemoteAppsResponse roundtrips cleanly`() {
        val payload = RemoteAppsResponse(
            ok = true,
            apps = listOf(
                RemoteTvAppDto("com.sabaidea.aparat.tv", "Aparat", "media"),
                RemoteTvAppDto("com.sabaidea.filimo.tv", "Filimo", "media"),
            ),
        )
        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<RemoteAppsResponse>(encoded)
        assertTrue(decoded.ok)
        assertEquals(2, decoded.apps.size)
        assertEquals("com.sabaidea.aparat.tv", decoded.apps[0].packageName)
    }

    @Test
    fun `RemoteAppLaunchRequest roundtrips packageName and deepLink`() {
        val req = RemoteAppLaunchRequest(packageName = "com.sabaidea.aparat.tv", deepLink = "aparat://home")
        val decoded = json.decodeFromString<RemoteAppLaunchRequest>(json.encodeToString(req))
        assertEquals("com.sabaidea.aparat.tv", decoded.packageName)
        assertEquals("aparat://home", decoded.deepLink)
    }
}
