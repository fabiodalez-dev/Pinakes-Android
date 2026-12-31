package com.pinakes.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Local cache database. V4 adds the usable return day, the server lateness and the pickup deadline
 * of a loan while keeping data cached by v3.
 * V5 preserves earlier caches and requests a full catalogue sync to populate set ISBNs.
 * The database is excluded from backups because it belongs to one instance and one user.
 */
@Database(
    entities = [CachedBook::class, CachedLoan::class, CachedWishlistItem::class, SyncMeta::class],
    version = 5,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun libraryDao(): LibraryDao
    abstract fun syncMetaDao(): SyncMetaDao

    companion object {
        const val FILE_NAME = "pinakes-cache.db"

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_books RENAME TO old_books")
                db.execSQL("CREATE TABLE cached_books (`id` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT, `author` TEXT, `publisher` TEXT, `genre` TEXT, `year` INTEGER, `language` TEXT, `mediaType` TEXT, `isbn13` TEXT, `isbn10` TEXT, `ean` TEXT, `pages` INTEGER, `description` TEXT, `locationLabel` TEXT, `coverUrl` TEXT, `copiesTotal` INTEGER NOT NULL, `copiesAvailable` INTEGER NOT NULL, `loanableNow` INTEGER NOT NULL, `isWanted` INTEGER NOT NULL, `updatedAt` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE cached_loans (`bucket` TEXT NOT NULL, `id` INTEGER NOT NULL, `position` INTEGER NOT NULL, `bookId` INTEGER NOT NULL, `title` TEXT NOT NULL, `coverUrl` TEXT, `status` TEXT NOT NULL, `statusLabel` TEXT, `requestedAt` TEXT, `loanedAt` TEXT, `dueAt` TEXT, `dueAttention` INTEGER NOT NULL, `returnedAt` TEXT, `renewals` INTEGER, `cancellable` INTEGER NOT NULL, `queuePosition` INTEGER, `requestedFrom` TEXT, `requestedTo` TEXT, `reservedAt` TEXT, `expiresAt` TEXT, PRIMARY KEY(`bucket`, `id`))")
                db.execSQL("CREATE TABLE cached_wishlist (`bookId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `title` TEXT NOT NULL, `author` TEXT, `year` INTEGER, `coverUrl` TEXT, `copiesAvailable` INTEGER NOT NULL, `loanableNow` INTEGER NOT NULL, PRIMARY KEY(`bookId`))")
                db.execSQL("CREATE TABLE sync_meta (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))")
                val fields = "id,title,subtitle,author,publisher,genre,year,language,mediaType,isbn13,coverUrl,copiesTotal,copiesAvailable,loanableNow"
                db.execSQL("INSERT INTO cached_books ($fields,isWanted,updatedAt) SELECT $fields,0,'' FROM old_books")
                db.execSQL("DROP TABLE old_books")
                db.execSQL("CREATE INDEX index_cached_books_title ON cached_books(title)")
                db.execSQL("CREATE INDEX index_cached_books_updatedAt ON cached_books(updatedAt)")
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_books ADD COLUMN searchKey TEXT NOT NULL DEFAULT ''")
                db.compileStatement("UPDATE cached_books SET searchKey=? WHERE id=?").use { update ->
                    db.query("SELECT id,title,subtitle,author,publisher,isbn13,isbn10,ean FROM cached_books ORDER BY id").use { rows ->
                        while (rows.moveToNext()) {
                            update.bindString(1, SearchText.key(rows.getString(1), rows.getString(2), rows.getString(3),
                                rows.getString(4), rows.getString(5), rows.getString(6), rows.getString(7)))
                            update.bindLong(2, rows.getLong(0))
                            update.executeUpdateDelete()
                        }
                    }
                }
            }
        }

        /** v4 keeps the v3 rows and adds the server calendar facts of a loan, null until the next refresh. */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_loans ADD COLUMN effectiveDueAt TEXT")
                db.execSQL("ALTER TABLE cached_loans ADD COLUMN isOverdue INTEGER")
                db.execSQL("ALTER TABLE cached_loans ADD COLUMN pickupDeadline TEXT")
            }
        }

        // Preserve offline rows until a successful full refresh supplies shared identifiers.
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Early v4 builds stored pickupDeadline alone. Keep any later calendar values.
                val columns = db.query("PRAGMA table_info(cached_loans)").use { cursor ->
                    buildSet { while (cursor.moveToNext()) add(cursor.getString(1)) }
                }
                if ("effectiveDueAt" !in columns) db.execSQL("ALTER TABLE cached_loans ADD COLUMN effectiveDueAt TEXT")
                if ("isOverdue" !in columns) db.execSQL("ALTER TABLE cached_loans ADD COLUMN isOverdue INTEGER")
                db.execSQL("ALTER TABLE cached_books ADD COLUMN isbnSet TEXT")
                db.execSQL("DELETE FROM sync_meta WHERE `key` IN ('catalog_server_time', 'catalog_last_full_at')")
            }
        }

        internal val MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    FILE_NAME,
                ).addMigrations(*MIGRATIONS)
                    .build().also { INSTANCE = it }
            }
    }
}
