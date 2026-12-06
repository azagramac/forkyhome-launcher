package dev.azagra.forkyhome

import android.app.Application
import dev.azagra.forkyhome.data.AppRepository
import dev.azagra.forkyhome.data.LauncherSettings
import dev.azagra.forkyhome.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn

class Container(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings = SettingsStore(app)
    val settingsState: StateFlow<LauncherSettings?> = settings.flow
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, null)
    val apps = AppRepository(app, scope)

    val homeEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)

    @Volatile
    var currentPage = 0
}

class LauncherApp : Application() {
    lateinit var container: Container
        private set

    override fun onCreate() {
        super.onCreate()
        container = Container(this)
        container.apps.start()
    }
}
