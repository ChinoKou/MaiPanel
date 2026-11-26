package io.github.chinokou.maipanel.core.data.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import java.nio.file.Path

internal actual fun createRoomDatabaseBuilder(path: Path?): RoomDatabase.Builder<MaiPanelRoomDatabase> =
    if (path != null) {
        Room.databaseBuilder<MaiPanelRoomDatabase>(name = path.toAbsolutePath().toString())
    } else {
        Room.inMemoryDatabaseBuilder<MaiPanelRoomDatabase>()
    }
