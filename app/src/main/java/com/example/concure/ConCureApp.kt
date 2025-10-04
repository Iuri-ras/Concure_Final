package com.example.concure

import android.app.Application
import com.example.concure.notifications.NotificationHelper
import com.example.concure.utils.PredictionHelper

class ConCureApp : Application() {
    val predictionHelper by lazy { PredictionHelper(this) }
    
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
    }
    
    companion object {
        @get:Synchronized
        val instance: ConCureApp get() = this as ConCureApp
    }
}
