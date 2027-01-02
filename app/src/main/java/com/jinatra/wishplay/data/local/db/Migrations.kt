package com.jinatra.wishplay.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE games ADD COLUMN releaseEvidenceJson TEXT NOT NULL DEFAULT '{}'")
        db.execSQL("ALTER TABLE wishlist ADD COLUMN trackedPlatformsJson TEXT DEFAULT NULL")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `library` (`gameId` TEXT NOT NULL, `status` TEXT NOT NULL, " +
                "`timesBeaten` INTEGER NOT NULL, `hoursPlayed` INTEGER NOT NULL, `rating` INTEGER NOT NULL, " +
                "`notes` TEXT NOT NULL, `ownedJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`gameId`))"
        )
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE wishlist ADD COLUMN targetPrice TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE library ADD COLUMN beatenAt INTEGER DEFAULT NULL")
    }
}
