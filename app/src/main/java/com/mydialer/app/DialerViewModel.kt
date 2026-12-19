package com.mydialer.app

import android.app.Application
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mydialer.app.data.AppSettings
import com.mydialer.app.data.CallEntry
import com.mydialer.app.data.CallLogRepository
import com.mydialer.app.data.Contact
import com.mydialer.app.data.ContactsRepository
import com.mydialer.app.telecom.CallPlacer
import com.mydialer.app.ui.Perms
import com.mydialer.app.update.UpdateChecker
import com.mydialer.app.update.UpdateState
import com.mydialer.app.util.T9
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Loaded(
    val contacts: List<Contact>,
    val calls: List<CallEntry>,
    val t9: List<T9.Indexed>,
    val byNumber: Map<String, Contact>,
)

class DialerViewModel(app: Application) : AndroidViewModel(app) {

    var contacts by mutableStateOf<List<Contact>>(emptyList())
        private set
    var calls by mutableStateOf<List<CallEntry>>(emptyList())
        private set
    var t9Index by mutableStateOf<List<T9.Indexed>>(emptyList())
        private set

    /** normalised number -> contact */
    var contactIndex by mutableStateOf<Map<String, Contact>>(emptyMap())
        private set

    var update by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    private var observing = false
    private var job: Job? = null
    private var updateJob: Job? = null

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refresh(debounce = true)
        }
    }

    fun refresh(debounce: Boolean = false) {
        val ctx = getApplication<Application>()
        if (!Perms.coreGranted(ctx)) return
        startObserving()
        job?.cancel()
        job = viewModelScope.launch {
            if (debounce) delay(300)
            val group = AppSettings.get(ctx).groupCalls
            val loaded = withContext(Dispatchers.IO) {
                val cs = ContactsRepository.load(ctx)
                val byNumber = ContactsRepository.indexByNumber(cs)
                val log = CallLogRepository.load(ctx, byNumber, CallPlacer.accounts(ctx), group)
                Loaded(cs, log, T9.index(cs), byNumber)
            }
            contacts = loaded.contacts
            calls = loaded.calls
            t9Index = loaded.t9
            contactIndex = loaded.byNumber
        }
    }

    private fun startObserving() {
        if (observing) return
        val resolver = getApplication<Application>().contentResolver
        try {
            resolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, observer)
            resolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, observer)
            observing = true
        } catch (e: SecurityException) {
            // Permission revoked; refresh() will retry later.
        }
    }

    // ---- updates ----------------------------------------------------------------------------

    private fun installedVersion(): String {
        val ctx = getApplication<Application>()
        return runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }
            .getOrNull() ?: "0"
    }

    /** Auto check: at most once a day, silent unless something new is found. */
    fun autoCheckForUpdate() {
        val s = AppSettings.get(getApplication<Application>())
        if (!s.autoUpdate || s.updateRepo.isBlank()) return
        if (System.currentTimeMillis() - s.lastUpdateCheck < 24L * 60 * 60 * 1000) return
        checkForUpdate(manual = false)
    }

    fun checkForUpdate(manual: Boolean) {
        val s = AppSettings.get(getApplication<Application>())
        if (update is UpdateState.Checking || update is UpdateState.Downloading) return
        val repo = s.updateRepo.trim()
        if (repo.isEmpty()) {
            if (manual) {
                update = UpdateState.Failed("Set the GitHub repository (owner/name) in Settings > Updates first.", true)
            }
            return
        }
        update = UpdateState.Checking
        updateJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { UpdateChecker.fetchLatest(repo, s.updateToken.trim()) }
            }
            s.lastUpdateCheck = System.currentTimeMillis()
            update = result.fold(
                onSuccess = { info ->
                    if (info != null && UpdateChecker.isNewer(info.version, installedVersion())) {
                        UpdateState.Available(info, manual)
                    } else {
                        UpdateState.UpToDate(manual)
                    }
                },
                onFailure = { e ->
                    if (manual) UpdateState.Failed(e.message ?: "Update check failed", true) else UpdateState.Idle
                },
            )
        }
    }

    fun downloadUpdate() {
        val current = update as? UpdateState.Available ?: return
        val info = current.info
        val ctx = getApplication<Application>()
        val token = AppSettings.get(ctx).updateToken.trim()
        update = UpdateState.Downloading(info, 0f)
        updateJob = viewModelScope.launch {
            try {
                val file = UpdateChecker.download(ctx, info, token) { p ->
                    update = UpdateState.Downloading(info, p)
                }
                update = UpdateState.Ready(info, file)
            } catch (e: kotlinx.coroutines.CancellationException) {
                update = UpdateState.Available(info, true)
                throw e
            } catch (e: Exception) {
                update = UpdateState.Failed(e.message ?: "Download failed", true)
            }
        }
    }

    fun cancelDownload() {
        updateJob?.cancel()
    }

    override fun onCleared() {
        if (observing) getApplication<Application>().contentResolver.unregisterContentObserver(observer)
        super.onCleared()
    }
}
