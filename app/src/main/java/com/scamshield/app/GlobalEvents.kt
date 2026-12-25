package com.scamshield.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.scamshield.app.util.Lambda1

class Event {
    private val liveData = MutableLiveData<Any?>()

    fun listen(callback: Lambda1<Any?>) {
        liveData.observeForever {
            callback(liveData.value)
        }
    }

    @Composable
    fun Listen(callback: Lambda1<Any?>) {
        val lifecycleOwner = LocalLifecycleOwner.current
        val latestCallback = rememberUpdatedState(callback)

        DisposableEffect(lifecycleOwner) {
            val observer: Observer<Any?> = Observer { latestCallback.value(it) }
            liveData.observe(lifecycleOwner, observer)

            onDispose {
                liveData.removeObserver(observer)
            }
        }
    }

    fun fire(parameter: Any? = null) {
        liveData.postValue(parameter)
    }
}

object Events {
    val onNewCall = Event()
    val historyUpdated = Event()
    val spamDbUpdated = Event()
    val configImported = Event()
}
