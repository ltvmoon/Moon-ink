package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val format: BookFormat,
    val sourcePath: String,
    val coverPath: String? = null,
    val coverDrawableName: String? = null,
    val currentPage: Int = 0,
    val totalPages: Int = 1,
    val currentChapterIndex: Int = 0,
    val progressFraction: Float = 0f,
    val lastReadAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val isBundled: Boolean = false,
    val folderId: String? = null,
    val driveFileId: String? = null
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: String,
    val pageIndex: Int,
    val chapterTitle: String,
    val snippet: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "support_links")
data class SupportLinkEntity(
    @PrimaryKey val id: String,
    val label: String,
    val url: String,
    val platform: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reading_days")
data class ReadingDayEntity(
    @PrimaryKey val dateKey: String,
    val secondsRead: Long = 0L,
    val wordsRead: Long = 0L,
    val petCreditedSeconds: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "active_pet")
data class ActivePetEntity(
    @PrimaryKey val id: Int = 1,
    val speciesId: String,
    val evolutionStage: Int = 0,
    val totalCreditedSeconds: Long = 0L,
    val dailyRawSeconds: Long = 0L,
    val dailyCreditedSeconds: Long = 0L,
    val activeDayKey: String,
    val cooldownUntilMs: Long = 0L,
    val lastReadAtMs: Long = 0L,
    val lastDecayCheckAtMs: Long = 0L,
    val isDead: Boolean = false,
    val isMatured: Boolean = false
)

@Entity(tableName = "matured_pets")
data class MaturedPetEntity(
    @PrimaryKey val id: String,
    val speciesId: String,
    val speciesName: String,
    val totalHours: Float,
    val maturedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "book_categories",
    primaryKeys = ["bookId", "categoryId"]
)
data class BookCategoryCrossRef(
    val bookId: String,
    val categoryId: String
)

class BookConverters {
    @TypeConverter
    fun fromFormat(format: BookFormat): String = format.name

    @TypeConverter
    fun toFormat(value: String): BookFormat =
        runCatching { BookFormat.valueOf(value) }.getOrDefault(BookFormat.TXT)
}

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY lastReadAt DESC, addedAt DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY addedAt DESC")
    suspend fun getAllBooksOnce(): List<BookEntity>

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getBookById(id: String): BookEntity?

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    fun observeBookById(id: String): Flow<BookEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: BookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBooks(books: List<BookEntity>)

    @Query("UPDATE books SET currentPage = :page, totalPages = :totalPages, currentChapterIndex = :chapterIndex, progressFraction = :progress, lastReadAt = :lastReadAt WHERE id = :id")
    suspend fun updateProgress(
        id: String,
        page: Int,
        totalPages: Int,
        chapterIndex: Int,
        progress: Float,
        lastReadAt: Long
    )

    @Query("UPDATE books SET folderId = :folderId WHERE id = :id")
    suspend fun moveBookToFolder(id: String, folderId: String?)

    @Query("UPDATE books SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromBooks(folderId: String)

    @Query("UPDATE books SET coverPath = :coverPath WHERE id = :id")
    suspend fun updateCoverPath(id: String, coverPath: String?)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun deleteBookById(id: String)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY pageIndex ASC")
    fun observeBookmarks(bookId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId AND pageIndex = :pageIndex LIMIT 1")
    suspend fun getBookmarkAt(bookId: String, pageIndex: Int): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE bookId = :bookId AND pageIndex = :pageIndex")
    suspend fun deleteBookmarkAt(bookId: String, pageIndex: Int)

    @Query("DELETE FROM bookmarks WHERE bookId = :bookId")
    suspend fun deleteBookmarksForBook(bookId: String)

    // Folders
    @Query("SELECT * FROM folders ORDER BY createdAt ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolderById(folderId: String)

    // Support Links
    @Query("SELECT * FROM support_links ORDER BY createdAt ASC")
    fun observeSupportLinks(): Flow<List<SupportLinkEntity>>

    @Query("SELECT COUNT(*) FROM support_links")
    suspend fun countSupportLinks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupportLink(link: SupportLinkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupportLinks(links: List<SupportLinkEntity>)

    @Query("DELETE FROM support_links WHERE id = :id")
    suspend fun deleteSupportLink(id: String)

    // Reading Days
    @Query("SELECT * FROM reading_days ORDER BY dateKey ASC")
    fun observeAllReadingDays(): Flow<List<ReadingDayEntity>>

    @Query("SELECT * FROM reading_days WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getReadingDay(dateKey: String): ReadingDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadingDay(day: ReadingDayEntity)

    // Active Pet
    @Query("SELECT * FROM active_pet WHERE id = 1 LIMIT 1")
    fun observeActivePet(): Flow<ActivePetEntity?>

    @Query("SELECT * FROM active_pet WHERE id = 1 LIMIT 1")
    suspend fun getActivePetOnce(): ActivePetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivePet(pet: ActivePetEntity)

    // Matured Pets
    @Query("SELECT * FROM matured_pets ORDER BY maturedAt DESC")
    fun observeMaturedPets(): Flow<List<MaturedPetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaturedPet(pet: MaturedPetEntity)

    // Categories
    @Query("SELECT * FROM categories ORDER BY createdAt ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countCategories(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteCategoryById(categoryId: String)

    // Book <-> Category Cross-refs
    @Query("SELECT * FROM book_categories")
    fun observeBookCategoryRefs(): Flow<List<BookCategoryCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookCategoryRef(ref: BookCategoryCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookCategoryRefs(refs: List<BookCategoryCrossRef>)

    @Query("DELETE FROM book_categories WHERE bookId = :bookId AND categoryId = :categoryId")
    suspend fun deleteBookCategoryRef(bookId: String, categoryId: String)

    @Query("DELETE FROM book_categories WHERE bookId = :bookId")
    suspend fun deleteCategoryRefsForBook(bookId: String)

    @Query("DELETE FROM book_categories WHERE categoryId = :categoryId")
    suspend fun deleteBookRefsForCategory(categoryId: String)
}

@Database(
    entities = [
        BookEntity::class,
        BookmarkEntity::class,
        FolderEntity::class,
        SupportLinkEntity::class,
        ReadingDayEntity::class,
        ActivePetEntity::class,
        MaturedPetEntity::class,
        CategoryEntity::class,
        BookCategoryCrossRef::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(BookConverters::class)
abstract class BookDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    companion object {
        @Volatile
        private var INSTANCE: BookDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN folderId TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS folders (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS support_links (
                        id TEXT NOT NULL PRIMARY KEY,
                        label TEXT NOT NULL,
                        url TEXT NOT NULL,
                        platform TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS reading_days (
                        dateKey TEXT NOT NULL PRIMARY KEY,
                        secondsRead INTEGER NOT NULL,
                        wordsRead INTEGER NOT NULL,
                        petCreditedSeconds INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS active_pet (
                        id INTEGER NOT NULL PRIMARY KEY,
                        speciesId TEXT NOT NULL,
                        evolutionStage INTEGER NOT NULL,
                        totalCreditedSeconds INTEGER NOT NULL,
                        dailyRawSeconds INTEGER NOT NULL,
                        dailyCreditedSeconds INTEGER NOT NULL,
                        activeDayKey TEXT NOT NULL,
                        cooldownUntilMs INTEGER NOT NULL,
                        lastReadAtMs INTEGER NOT NULL,
                        lastDecayCheckAtMs INTEGER NOT NULL,
                        isDead INTEGER NOT NULL,
                        isMatured INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS matured_pets (
                        id TEXT NOT NULL PRIMARY KEY,
                        speciesId TEXT NOT NULL,
                        speciesName TEXT NOT NULL,
                        totalHours REAL NOT NULL,
                        maturedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS categories (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        iconId TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS book_categories (
                        bookId TEXT NOT NULL,
                        categoryId TEXT NOT NULL,
                        PRIMARY KEY(bookId, categoryId)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN driveFileId TEXT")
            }
        }

        fun getInstance(context: Context): BookDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BookDatabase::class.java,
                    "cartaink_library.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
