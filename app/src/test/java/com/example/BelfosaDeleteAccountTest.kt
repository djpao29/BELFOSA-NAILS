package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BelfosaDatabase
import com.example.data.BelfosaRepository
import com.example.viewmodel.BelfosaViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BelfosaDeleteAccountTest {

    @Test
    fun `phone data and login are kept when the cloud cannot be deleted`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BelfosaDatabase::class.java).build()
        val vm = BelfosaViewModel(repository = BelfosaRepository(db.dao()), firestoreSync = null)
        var phoneDeleted = false

        val result = vm.deleteAccount { phoneDeleted = true }

        assertTrue(result.isFailure)
        assertFalse(phoneDeleted)
    }
}
