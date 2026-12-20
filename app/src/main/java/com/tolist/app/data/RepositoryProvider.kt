package com.tolist.app.data

import android.content.Context

/**
 * Single construction point for ToListRepository. The activity, reminder
 * receivers and widgets all share one instance, the same way the database
 * itself is a process wide singleton.
 */
object RepositoryProvider {
    @Volatile
    private var instance: ToListRepository? = null

    fun get(context: Context): ToListRepository =
        instance ?: synchronized(this) {
            instance ?: ToListRepository(context.applicationContext).also { instance = it }
        }
}
