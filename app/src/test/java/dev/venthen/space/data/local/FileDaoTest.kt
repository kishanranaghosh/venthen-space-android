package dev.venthen.space.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FileDaoTest {

    private lateinit var database: VenthenDatabase
    private lateinit var dao: FileDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, VenthenDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.fileDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `partitions cached metadata by ownerId and clears on sign-out`() = runTest {
        val userAFile = FileEntity(
            ownerId = "user_A",
            id = "item-1",
            name = "Alpha.pdf",
            parentId = null,
            mimeType = "application/pdf",
            size = 1024L,
            isFolder = false,
            isStarred = true,
            isTrash = false,
            createdAtEpochMs = 100L,
            updatedAtEpochMs = 200L
        )
        val userBFile = userAFile.copy(ownerId = "user_B", id = "item-2", name = "Beta.png")

        dao.upsertAll(listOf(userAFile, userBFile))

        val aItems = dao.observeFolderContents("user_A", null).first()
        val bItems = dao.observeFolderContents("user_B", null).first()

        assertEquals(1, aItems.size)
        assertEquals("Alpha.pdf", aItems.first().name)
        assertEquals(1, bItems.size)
        assertEquals("Beta.png", bItems.first().name)

        dao.clearAll()
        assertTrue(dao.observeFolderContents("user_A", null).first().isEmpty())
        assertTrue(dao.observeFolderContents("user_B", null).first().isEmpty())
    }

    @Test
    fun `FileEntity schema stores metadata only without fileUrl, thumbnailUrl, or provider secrets`() {
        val fieldNames = FileEntity::class.java.declaredFields.map { it.name }.toSet()
        assertFalse(fieldNames.contains("fileUrl"))
        assertFalse(fieldNames.contains("thumbnailUrl"))
        assertFalse(fieldNames.contains("providerFileId"))
        assertFalse(fieldNames.contains("apiKey"))
        assertFalse(fieldNames.contains("token"))
    }
}
