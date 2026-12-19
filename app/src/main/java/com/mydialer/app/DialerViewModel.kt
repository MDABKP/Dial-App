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
import com.mydialer.app.ui.Perms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DialerViewModel(app: Application) : AndroidViewModel(app) {

    var contacts by mutableStateOf<List<Contact>>(emptyList())
        private set
    var calls by mutableStateOf<List<CallEntry>>(emptyList())
        private set

    private var observing = false
    private var job: Job? = null

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refresh(debounce = true)
        }
    }

    fun refresh(debounce: Boolean = false) {
        val ctx = getApplication<Application>()
        AppSettings.init(ctx)
        if (!Perms.coreGranted(ctx)) return
        startObserving()
        job?.cancel()
        job = viewModelScope.launch {
            if (debounce) delay(300)
            val (c, l) = withContext(Dispatchers.IO) {
                val cs = ContactsRepository.load(ctx, AppSettings.contactSortLast)
                cs to CallLogRepository.load(ctx, ContactsRepository.indexByNumber(cs), AppSettings.groupCalls)
            }
            contacts = c
            calls = l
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

    override fun onCleared() {
        if (observing) getApplication<Application>().contentResolver.unregisterContentObserver(observer)
        super.onCleared()
    }
}
