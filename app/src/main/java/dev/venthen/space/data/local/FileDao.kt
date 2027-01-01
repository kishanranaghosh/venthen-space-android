package dev.venthen.space.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FileDao {

    @Query(
        """
        SELECT * FROM space_items
        WHERE ownerId = :ownerId
          AND ((:parentId IS NULL AND parentId IS NULL) OR parentId = :parentId)
          AND isTrash = 0
        ORDER BY isFolder DESC, name COLLATE NOCASE ASC
        """
    )
    fun observeFolderContents(ownerId: String, parentId: String?): Flow<List<FileEntity>>

    @Query(
        """
        SELECT * FROM space_items
        WHERE ownerId = :ownerId
          AND isStarred = 1
          AND isTrash = 0
        ORDER BY isFolder DESC, name COLLATE NOCASE ASC
        """
    )
    fun observeStarredItems(ownerId: String): Flow<List<FileEntity>>

    @Query(
        """
        SELECT * FROM space_items
        WHERE ownerId = :ownerId
          AND isTrash = 1
        ORDER BY updatedAtEpochMs DESC
        """
    )
    fun observeTrashItems(ownerId: String): Flow<List<FileEntity>>

    @Query("SELECT * FROM space_items WHERE ownerId = :ownerId AND id = :id LIMIT 1")
    fun observeItem(ownerId: String, id: String): Flow<FileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<FileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FileEntity)

    @Query(
        """
        DELETE FROM space_items
        WHERE ownerId = :ownerId
          AND ((:parentId IS NULL AND parentId IS NULL) OR parentId = :parentId)
        """
    )
    suspend fun deleteFolderChildren(ownerId: String, parentId: String?)

    @Transaction
    suspend fun replaceFolderChildren(
        ownerId: String,
        parentId: String?,
        items: List<FileEntity>
    ) {
        deleteFolderChildren(ownerId, parentId)
        if (items.isNotEmpty()) {
            upsertAll(items)
        }
    }

    @Transaction
    suspend fun replaceAllForOwner(ownerId: String, items: List<FileEntity>) {
        deleteAllForOwner(ownerId)
        if (items.isNotEmpty()) {
            upsertAll(items)
        }
    }

    @Query("DELETE FROM space_items WHERE ownerId = :ownerId AND id = :id")
    suspend fun deleteById(ownerId: String, id: String)

    @Query("DELETE FROM space_items WHERE ownerId = :ownerId AND isTrash = 1")
    suspend fun deleteTrashedForOwner(ownerId: String)

    @Query("DELETE FROM space_items WHERE ownerId = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)

    @Query("DELETE FROM space_items")
    suspend fun clearAll()
}
