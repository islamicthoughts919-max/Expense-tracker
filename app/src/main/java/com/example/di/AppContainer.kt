package com.example.di

import android.content.Context
import com.example.data.db.ExpenseDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.repository.ExpenseRepository
import com.example.sync.SmsSourceReader
import com.example.sync.SyncCoordinator

class AppContainer(context: Context) {
    val database: ExpenseDatabase = ExpenseDatabase.getInstance(context)
    val preferences: AppPreferences = AppPreferences(context)
    val repository: ExpenseRepository = ExpenseRepository(database)
    val smsSourceReader: SmsSourceReader = SmsSourceReader(context)
    val syncCoordinator: SyncCoordinator = SyncCoordinator(
        db = database,
        repository = repository,
        smsReader = smsSourceReader,
        preferences = preferences
    )
}
