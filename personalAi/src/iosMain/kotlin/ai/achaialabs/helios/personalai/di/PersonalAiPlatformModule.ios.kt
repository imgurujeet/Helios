package ai.achaialabs.helios.personalai.di

import ai.achaialabs.helios.personalai.data.PERSONAL_AI_DB_NAME
import ai.achaialabs.helios.personalai.data.PersonalAiDatabase
import ai.achaialabs.helios.personalai.engine.NoOnDeviceModel
import ai.achaialabs.helios.personalai.engine.OnDeviceModel
import ai.achaialabs.helios.personalai.sources.GoogleSourceReader
import ai.achaialabs.helios.personalai.sources.NoGoogleSourceReader
import androidx.room.Room
import ai.achaialabs.helios.personalai.data.buildPersonalAiDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

/** iOS: local rules + online only for now; manual context only. */
@OptIn(ExperimentalForeignApi::class)
actual val personalAiPlatformModule: Module = module {
    single<PersonalAiDatabase> {
        val dir = NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = false,
            error = null
        )?.path ?: ""
        buildPersonalAiDatabase(Room.databaseBuilder<PersonalAiDatabase>(name = "$dir/$PERSONAL_AI_DB_NAME"))
    }
    single<OnDeviceModel> { NoOnDeviceModel }
    single<GoogleSourceReader> { NoGoogleSourceReader }
}
