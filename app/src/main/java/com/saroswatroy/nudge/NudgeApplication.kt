package com.saroswatroy.nudge

import android.app.Application
import android.content.Context
import com.saroswatroy.nudge.alarm.Notifications
import com.saroswatroy.nudge.alarm.Summary
import com.saroswatroy.nudge.data.NudgeDb
import com.saroswatroy.nudge.data.Prefs
import com.saroswatroy.nudge.data.Repo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class NudgeApplication : Application() {
    lateinit var repo: Repo
        private set
    lateinit var prefs: Prefs
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        repo = Repo(this, NudgeDb.create(this).dao())
        prefs = Prefs(this)
        Notifications.createChannel(this)
        scope.launch {
            runCatching { Summary.schedule(this@NudgeApplication, prefs.settings.first()) }
        }
    }
}

val Context.app: NudgeApplication
    get() = applicationContext as NudgeApplication
