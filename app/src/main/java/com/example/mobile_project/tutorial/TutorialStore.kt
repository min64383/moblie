package com.example.mobile_project.tutorial

import android.content.Context

class TutorialStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("pooang_tutorial", Context.MODE_PRIVATE)

    fun load(): TutorialProgress = TutorialProgress.restore(
        preferences.getStringSet("seen", emptySet()).orEmpty().toSet()
    )

    fun save(progress: TutorialProgress) {
        preferences.edit().putStringSet("seen", progress.seen.toSet()).apply()
    }
}
