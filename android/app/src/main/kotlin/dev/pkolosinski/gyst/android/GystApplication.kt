package dev.pkolosinski.gyst.android

import android.app.Application
import android.util.Log
import com.powersync.DatabaseDriverFactory
import com.powersync.PowerSyncDatabase
import dev.pkolosinski.gyst.sync.AppSchema
import dev.pkolosinski.gyst.sync.GystBackendConnector
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GystApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal val database by lazy {
        PowerSyncDatabase(
            factory = DatabaseDriverFactory(this),
            schema = AppSchema,
            dbDirectory = filesDir.path,
            scope = appScope,
        )
    }

    override fun onCreate() {
        super.onCreate()
        val connector = GystBackendConnector(
            HttpClient(OkHttp),
            BuildConfig.SERVER_URL,
            BuildConfig.POWERSYNC_URL,
        )
        appScope.launch {
            try {
                database.connect(connector)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e("GystApplication", "Could not start sync", failure)
            }
        }
    }
}
