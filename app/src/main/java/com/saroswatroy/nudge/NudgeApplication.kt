package com.saroswatroy.nudge

import android.app.Application
import android.content.Context
import com.saroswatroy.nudge.alarm.Notifications
import com.saroswatroy.nudge.data.NudgeDb
import com.saroswatroy.nudge.data.Prefs
import com.saroswatroy.nudge.data.Repo

class NudgeApplication : Application() {
    lateinit var repo: Repo
        private set
    lateinit var prefs: Prefs
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repo(this, NudgeDb.create(this).dao())
        prefs = Prefs(this)
        Notifications.createChannel(this)
    }
}

val Context.app: NudgeApplication
    get() = applicationContext as NudgeApplication
